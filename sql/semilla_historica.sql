-- =====================================================================
--  ERP Galax — SEMILLA HISTÓRICA (12 meses de operación simulada)
--
--  Genera un año de uso realista del ERP, día a día, usando la propia BD
--  como estado: las ventas solo consumen stock que las compras repusieron,
--  así stock, lotes (FEFO), kardex, puntos, CxP, arqueos y planillas
--  quedan coherentes ENTRE SÍ y con las reglas de los controladores Java:
--
--   · Ticket GLX-%06d con número = id_ticket (TicketDAO.siguienteNumeroCorrelativo)
--   · subtotal ítem = round(precio × cant × (1 − round(desc/100,4)), 2)   (VentaController)
--   · movimiento_stock: 1 por producto del ticket, ref "Venta #n"; INGRESO ref "OC-n";
--     BAJA ref "BAJA-MOTIVO"; CAMBIO ref "Cambio ticket GLX-…";
--     REEMBOLSO ref "Reembolso ticket GLX-… (producto retenido)" sin tocar stock
--   · cierre de caja: total_efectivo_calc = neto (ventas efectivo − reembolsos
--     de la ventana del turno); CON_DIFERENCIA si |contado − neto| ≥ 0.005  (CajaController)
--   · OC ≤ umbral (S/1000) auto-APROBADA por su creador con la observación
--     "Aprobación automática (total dentro del umbral)"  (ComprasController)
--   · recepción: lote L-AAAA-NNN solo perecibles, costo promedio ponderado a 4
--     decimales, CxP por lo recibido (contado → pago EFECTIVO automático;
--     crédito → vencimiento +30 días)  (InventarioController/ComprasController)
--   · planilla: neto = sueldo × min(días PRESENTE/TARDANZA, 26)/26; al pagarla
--     se crea el gasto PERSONAL "Planilla YYYY-MM"  (RrhhController)
--   · evaluación: 7 criterios, puntaje cabecera = promedio (EvaluacionDAO)
--   · puntos: ACUMULA floor(total×1); CANJE 100 pts = S/ 1  (VentaController)
--   · promociones: mejor % por ítem con id_promocion (PromocionController)
--   · segmento recalculado al final con la ventana de 90 días (SegmentoController)
--
--  REQUISITO: correr ANTES sql/reset_erp.sql (este script exige la BD vacía).
--  Determinista: setseed fijo → mismas corridas producen los mismos datos.
--  Duración estimada: 2–8 minutos (≈28,000 ventas, ≈60,000 ítems).
--
--  Uso:  docker exec -i galax_erp_db psql -U galax -d galax_erp < sql/semilla_historica.sql
-- =====================================================================

\set ON_ERROR_STOP on
SET client_min_messages = WARNING;

BEGIN;

SELECT setseed(0.4237);

-- ---------------------------------------------------------------------
-- 0) Guardas: BD limpia y usuarios base presentes
-- ---------------------------------------------------------------------
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM venta) OR EXISTS (SELECT 1 FROM producto) THEN
        RAISE EXCEPTION 'La BD no está vacía: ejecute primero sql/reset_erp.sql';
    END IF;
    IF (SELECT count(*) FROM usuario
         WHERE usuario IN ('admin','cajero01','gerente_test')) <> 3 THEN
        RAISE EXCEPTION 'Faltan los usuarios base (admin, cajero01, gerente_test)';
    END IF;
END $$;

-- ---------------------------------------------------------------------
-- Helpers aleatorios (viven solo en esta sesión)
-- ---------------------------------------------------------------------
CREATE FUNCTION pg_temp.ri(a int, b int) RETURNS int
    LANGUAGE sql AS 'SELECT a + floor(random() * (b - a + 1))::int';

CREATE FUNCTION pg_temp.rn(a numeric, b numeric) RETURNS numeric
    LANGUAGE sql AS 'SELECT round((a + random() * (b - a))::numeric, 2)';

CREATE FUNCTION pg_temp.prob(p numeric) RETURNS boolean
    LANGUAGE sql AS 'SELECT random() < p';

-- ---------------------------------------------------------------------
-- 1) MAESTROS: empleados, proveedores, catálogo, clientes, promociones,
--    metas y presupuestos. (Las tablas tmp_* guían al simulador.)
-- ---------------------------------------------------------------------
CREATE TEMP TABLE tmp_cfg (
    v_ini     date,          -- primer día simulado
    v_fin     date           -- último día simulado (ayer)
);
INSERT INTO tmp_cfg
SELECT (date_trunc('month', CURRENT_DATE) - interval '12 months')::date,
       CURRENT_DATE - 1;

-- Catálogo interno del generador: precio vigente (cambia con historial_precio),
-- popularidad (peso), vida útil del perecible y proveedor principal.
CREATE TEMP TABLE tmp_prod (
    id_producto int PRIMARY KEY,
    precio      numeric(10,2) NOT NULL,   -- precio de venta VIGENTE
    costo_ref   numeric(12,4) NOT NULL,   -- costo de lista del proveedor
    peso        numeric(6,2)  NOT NULL,   -- popularidad relativa
    vida_dias   int,                      -- solo perecibles
    id_prov     int NOT NULL
);

-- Clientes: ventana de actividad y frecuencia de compra.
CREATE TEMP TABLE tmp_cli (
    id_cliente   int PRIMARY KEY,
    peso         numeric(6,2) NOT NULL,
    activo_desde date NOT NULL,
    activo_hasta date                      -- NULL = sigue activo
);

-- Plantel de cajeros y su ventana laboral (rotación de personal): cada día
-- operativo el register lo atiende UNO de los cajeros activos ese día
-- (regla del TPS: un solo turno abierto a la vez).
CREATE TEMP TABLE tmp_cajeros (
    id_usuario     int  NOT NULL,
    nombre_usuario text NOT NULL,
    activo_desde   date NOT NULL,
    activo_hasta   date                      -- NULL = sigue trabajando
);

-- Agenda del simulador (eventos futuros creados por eventos pasados)
CREATE TEMP TABLE tmp_recep_prog  (id_orden int, fecha date, parcial boolean);
CREATE TEMP TABLE tmp_pago_prog   (id_cxp int, fecha date, monto numeric(12,2));
CREATE TEMP TABLE tmp_plan_pago   (id_planilla int, fecha date, periodo char(7), total numeric(12,2));
CREATE TEMP TABLE tmp_eval_aprob  (id_evaluacion int, fecha date);
CREATE TEMP TABLE tmp_dev_hechas  (id_venta int PRIMARY KEY);

DO $$
DECLARE
    c_ini date; c_fin date;
    v_admin int; v_cajero int; v_gerente int;
    v_cajero2 int; v_cajero3 int;            -- cuentas de los cajeros que entran/salen
    v_rosa_last date; v_diego_hire date;     -- rotación de personal (renuncia / contratación)
    v_cat_ab int; v_cat_sn int; v_cat_be int; v_cat_li int;
    v_cat_la int; v_cat_hi int; v_cat_lz int; v_cat_ot int;
    v_id int;
    v_mes date; v_per char(7); v_factor numeric;
    v_nombres text[] := ARRAY['María','José','Luis','Carmen','Jorge','Rosa','Carlos','Ana',
        'Miguel','Julia','Pedro','Elena','Víctor','Sofía','Raúl','Patricia','Daniel','Silvia',
        'Óscar','Teresa','Hugo','Gladys','Iván','Norma','Walter'];
    v_apellidos text[] := ARRAY['García','Rodríguez','López','Vásquez','Torres','Flores',
        'Castillo','Rojas','Díaz','Paredes','Mendoza','Aguilar','Chávez','Vega','Salinas',
        'Ríos','Campos','Reyes','Ortiz','Miranda','Cruz','Ponce','Ibáñez','Zavaleta','Alva'];
    i int;
BEGIN
    SELECT v_ini, v_fin INTO c_ini, c_fin FROM tmp_cfg;
    SELECT id_usuario INTO v_admin   FROM usuario WHERE usuario = 'admin';
    SELECT id_usuario INTO v_cajero  FROM usuario WHERE usuario = 'cajero01';
    SELECT id_usuario INTO v_gerente FROM usuario WHERE usuario = 'gerente_test';

    SELECT id_categoria INTO v_cat_ab FROM categoria WHERE nombre = 'ABARROTES';
    SELECT id_categoria INTO v_cat_sn FROM categoria WHERE nombre = 'SNACKS';
    SELECT id_categoria INTO v_cat_be FROM categoria WHERE nombre = 'BEBIDAS';
    SELECT id_categoria INTO v_cat_li FROM categoria WHERE nombre = 'LICORES';
    SELECT id_categoria INTO v_cat_la FROM categoria WHERE nombre = 'LÁCTEOS';
    SELECT id_categoria INTO v_cat_hi FROM categoria WHERE nombre = 'HIGIENE';
    SELECT id_categoria INTO v_cat_lz FROM categoria WHERE nombre = 'LIMPIEZA';
    SELECT id_categoria INTO v_cat_ot FROM categoria WHERE nombre = 'OTROS';

    -- Rotación de personal: Rosa (cajero02) trabaja los primeros 8 meses y
    -- renuncia; Diego (cajero03) la reemplaza desde el mes 9. Fechas relativas
    -- al inicio para que el guion sea robusto ante la fecha en que se corra.
    v_rosa_last  := (c_ini + interval '8 months' - interval '1 day')::date;  -- último día de Rosa
    v_diego_hire := (c_ini + interval '8 months')::date;                     -- ingreso de Diego

    -- ── Cuentas de acceso de los cajeros que entran en el año ───────────
    -- El hash usa el MISMO algoritmo del app (SHA-256 sobre 'GALAX_TPS_2026_'||clave,
    -- PasswordHasher.java). sha256() es nativa de PostgreSQL ≥ 11: contraseña = usuario.
    INSERT INTO usuario (usuario, password_hash, rol, estado, fecha_creacion, id_admin_creador)
    VALUES ('cajero02', encode(sha256(('GALAX_TPS_2026_cajero02')::bytea), 'hex'),
            'CAJERO', 'ACTIVO', (c_ini - 6) + time '09:10', v_admin)
    RETURNING id_usuario INTO v_cajero2;

    INSERT INTO usuario (usuario, password_hash, rol, estado, fecha_creacion, id_admin_creador)
    VALUES ('cajero03', encode(sha256(('GALAX_TPS_2026_cajero03')::bytea), 'hex'),
            'CAJERO', 'ACTIVO', v_diego_hire + time '08:20', v_admin)
    RETURNING id_usuario INTO v_cajero3;

    -- ── Empleados: 1 admin + 1 gerente + 3 cajeros (con rotación) + almacenero ──
    INSERT INTO empleado (dni, nombres, apellidos, cargo, tipo_contrato,
                          fecha_ingreso, remuneracion_base, estado, id_usuario) VALUES
        ('74136656','Bryan','Vásquez Castillo','Administrador','INDEFINIDO',
         c_ini - 20, 1600.00, 'ACTIVO', v_admin),
        ('42718395','Carmen','Ríos Paredes','Gerente','INDEFINIDO',
         c_ini - 25, 2000.00, 'ACTIVO', v_gerente),
        -- Julio: cajero veterano (cuenta cajero01), presente todo el año
        ('18832323','Julio','Castillo Rojas','Cajero','INDEFINIDO',
         c_ini - 15, 1300.00, 'ACTIVO', v_cajero),
        -- Rosa: cajera (cuenta cajero02) que RENUNCIA a los 8 meses
        ('45877120','Rosa','Flores Ramírez','Cajero','PLAZO_FIJO',
         c_ini - 8, 1200.00, 'ACTIVO', v_cajero2),
        -- Diego: cajero (cuenta cajero03) CONTRATADO para reemplazar a Rosa
        ('47031982','Diego','Mendoza Salinas','Cajero','PLAZO_FIJO',
         v_diego_hire, 1200.00, 'ACTIVO', v_cajero3),
        -- Marcos: almacenero sin cuenta de acceso; entra en el 2.º mes
        ('47502183','Marcos','Herrera Campos','Almacenero','PLAZO_FIJO',
         c_ini + 31, 1130.00, 'ACTIVO', NULL);

    -- Roster de caja: quién puede atender el register cada día
    INSERT INTO tmp_cajeros (id_usuario, nombre_usuario, activo_desde, activo_hasta) VALUES
        (v_cajero,  'cajero01', c_ini,        NULL),           -- Julio: todo el año
        (v_cajero2, 'cajero02', c_ini,        v_rosa_last),    -- Rosa: hasta que renuncia
        (v_cajero3, 'cajero03', v_diego_hire, NULL);           -- Diego: desde su contratación

    -- ── Proveedores ─────────────────────────────────────────────────────
    INSERT INTO proveedor (ruc, razon_social, contacto, telefono, condicion_pago) VALUES
        ('20481234561','Distribuidora Norteña SAC',        'Ricardo Salas',   '944123001','CREDITO'),
        ('20512345672','Comercial Gloria del Norte EIRL',  'Marta Espinoza',  '944123002','CREDITO'),
        ('20487654323','Distribuciones Libertad SRL',      'Pablo Quiroz',    '944123003','CREDITO'),
        ('20536789014','Snacks & Golosinas del Perú SAC',  'Karina Medina',   '944123004','CONTADO'),
        ('20498765435','Higiene Total Distribuciones EIRL','Fernando Ruiz',   '944123005','CONTADO'),
        ('20524681356','Mayorista El Porteño SAC',         'Susana Valdez',   '944123006','CREDITO'),
        ('20551234567','Frutos y Perecibles Trujillo SAC', 'Gustavo Aliaga',  '944123007','CONTADO');

    -- ── Catálogo (62 productos; costo ≈ 68–78% del precio según rubro) ──
    -- columnas: codigo, nombre, cat(1..8 = índice de la lista canónica),
    --           precio, peso(popularidad), stock_min, perecible, vida, prov
    CREATE TEMP TABLE tmp_cat_src (codigo text, nombre text, cat int, pv numeric,
                                   peso numeric, smin int, per boolean, vida int, prov int);
    INSERT INTO tmp_cat_src VALUES
        ('7750100010017','Arroz Costeño Extra 750g',        1, 4.50, 6.0, 24, false, NULL, 1),
        ('7750100010024','Azúcar Rubia Cartavio 1kg',       1, 4.20, 5.0, 20, false, NULL, 1),
        ('7750100010031','Aceite Primor 900ml',             1, 9.50, 4.0, 14, false, NULL, 1),
        ('7750100010048','Fideos Don Vittorio Spaghetti 500g',1,3.80, 5.0, 20, false, NULL, 1),
        ('7750100010055','Atún Florida Trozos 170g',        1, 6.90, 4.0, 16, false, NULL, 1),
        ('7750100010062','Lentejas Paisana 500g',           1, 4.00, 3.0, 10, false, NULL, 6),
        ('7750100010079','Sal de Mesa Emsal 1kg',           1, 1.80, 2.0,  8, false, NULL, 6),
        ('7750100010086','Harina Blanca Flor 1kg',          1, 5.20, 2.0,  8, false, NULL, 6),
        ('7750100010093','Avena 3 Ositos 270g',             1, 3.20, 3.0, 10, false, NULL, 6),
        ('7750100010109','Café Altomayo Clásico 45g',       1, 5.50, 3.0, 10, false, NULL, 6),
        ('7750100010116','Pan de Molde Bimbo Blanco 500g',  1, 6.50, 5.0, 12, true,  15,   7),
        ('7750100020016','Papas Lay''s Clásicas 42g',       2, 2.00, 8.0, 30, false, NULL, 4),
        ('7750100020023','Doritos Queso 48g',               2, 2.20, 6.0, 24, false, NULL, 4),
        ('7750100020030','Chizitos 24g',                    2, 1.00, 7.0, 28, false, NULL, 4),
        ('7750100020047','Galletas Soda Field 6pk',         2, 1.50, 5.0, 20, false, NULL, 4),
        ('7750100020054','Galletas Oreo 36g',               2, 2.50, 6.0, 24, false, NULL, 4),
        ('7750100020061','Galletas Casino Fresa 43g',       2, 1.20, 6.0, 24, false, NULL, 4),
        ('7750100020078','Chocolate Sublime 30g',           2, 2.50, 6.0, 24, false, NULL, 4),
        ('7750100020085','Chocolate Princesa 32g',          2, 2.20, 4.0, 16, false, NULL, 4),
        ('7750100020092','Cua Cua 18g',                     2, 0.80, 5.0, 20, false, NULL, 4),
        ('7750100020108','Maní Salado Karinto 38g',         2, 1.50, 4.0, 16, false, NULL, 4),
        ('7750100030015','Inca Kola 500ml',                 3, 3.00, 9.0, 36, false, NULL, 3),
        ('7750100030022','Coca-Cola 500ml',                 3, 3.00, 9.0, 36, false, NULL, 3),
        ('7750100030039','Agua San Luis 625ml',             3, 1.50, 8.0, 32, false, NULL, 3),
        ('7750100030046','Agua San Mateo 600ml',            3, 2.00, 5.0, 20, false, NULL, 3),
        ('7750100030053','Sporade Tropical 500ml',          3, 2.50, 5.0, 20, false, NULL, 3),
        ('7750100030060','Frugos del Valle Durazno 400ml',  3, 2.00, 5.0, 20, false, NULL, 3),
        ('7750100030077','Cifrut Citrus Punch 500ml',       3, 1.50, 6.0, 24, false, NULL, 3),
        ('7750100030084','Pulp Durazno 1L',                 3, 4.50, 3.0, 12, false, NULL, 3),
        ('7750100030091','Volt Energizante 300ml',          3, 2.50, 6.0, 24, false, NULL, 3),
        ('7750100030107','Coca-Cola 1.5L',                  3, 7.50, 4.0, 16, false, NULL, 3),
        ('7750100030114','Inca Kola 1.5L',                  3, 7.50, 4.0, 16, false, NULL, 3),
        ('7750100040014','Cerveza Pilsen Callao 305ml',     4, 4.50, 6.0, 30, false, NULL, 3),
        ('7750100040021','Cerveza Cristal 650ml',           4, 8.00, 5.0, 24, false, NULL, 3),
        ('7750100040038','Cerveza Cusqueña Dorada 330ml',   4, 5.50, 4.0, 18, false, NULL, 3),
        ('7750100040045','Ron Cartavio Black 750ml',        4,28.00, 2.0,  6, false, NULL, 3),
        ('7750100040052','Vino Tabernero Borgoña 750ml',    4,25.00, 2.0,  6, false, NULL, 3),
        ('7750100040069','Pisco Queirolo Quebranta 750ml',  4,35.00, 1.0,  4, false, NULL, 3),
        ('7750100050013','Leche Gloria Entera 400g',        5, 4.50, 7.0, 28, true, 300,  2),
        ('7750100050020','Leche Laive UHT 1L',              5, 5.80, 4.0, 14, true, 120,  2),
        ('7750100050037','Yogurt Gloria Fresa 1L',          5, 6.50, 5.0, 16, true,  30,  2),
        ('7750100050044','Yogurt Milkito Vainilla 1L',      5, 6.00, 3.0, 10, true,  30,  2),
        ('7750100050051','Queso Fresco Laive 250g',         5, 9.50, 3.0, 10, true,  25,  7),
        ('7750100050068','Mantequilla Laive 200g',          5, 8.50, 2.0,  8, true,  60,  7),
        ('7750100050075','Huevos Pardos x15',               5, 9.00, 5.0, 14, true,  21,  7),
        ('7750100050082','Jamonada de Pollo Laive 200g',    5, 6.50, 3.0, 10, true,  30,  7),
        ('7750100060012','Papel Higiénico Suave 2pk',       6, 4.50, 5.0, 18, false, NULL, 5),
        ('7750100060029','Papel Higiénico Elite 4pk',       6, 8.50, 3.0, 10, false, NULL, 5),
        ('7750100060036','Jabón Camay Clásico 90g',         6, 3.00, 3.0, 12, false, NULL, 5),
        ('7750100060043','Shampoo H&S Sachet 10ml',         6, 1.00, 5.0, 24, false, NULL, 5),
        ('7750100060050','Pasta Dental Colgate 75ml',       6, 5.50, 3.0, 12, false, NULL, 5),
        ('7750100060067','Toallas Nosotras x10',            6, 6.50, 3.0, 10, false, NULL, 5),
        ('7750100060074','Desodorante Rexona Sachet',       6, 1.50, 4.0, 16, false, NULL, 5),
        ('7750100070011','Detergente Bolívar 360g',         7, 5.50, 4.0, 16, false, NULL, 5),
        ('7750100070028','Lejía Clorox 345g',               7, 2.50, 4.0, 14, false, NULL, 5),
        ('7750100070035','Jabón Bolívar Barra 210g',        7, 3.50, 3.0, 12, false, NULL, 5),
        ('7750100070042','Lavavajillas Ayudín 180g',        7, 3.00, 3.0, 12, false, NULL, 5),
        ('7750100070059','Ambientador Sapolio 360ml',       7, 6.50, 2.0,  6, false, NULL, 5),
        ('7750100080010','Pilas Panasonic AA x2',           8, 6.50, 2.0,  8, false, NULL, 6),
        ('7750100080027','Fósforos Llama x10',              8, 1.00, 3.0, 12, false, NULL, 6),
        ('7750100080034','Velas Estándar x4',               8, 3.50, 2.0,  8, false, NULL, 6),
        ('7750100080041','Encendedor Torch',                8, 2.50, 2.0,  8, false, NULL, 6);

    -- Los índices 1..8 del listado se remapean a los ids reales por nombre.
    INSERT INTO producto (codigo_barras, nombre, id_categoria, precio_venta,
                          costo_promedio, stock, stock_minimo, es_perecible, estado)
    SELECT s.codigo, s.nombre,
           CASE s.cat WHEN 1 THEN v_cat_ab WHEN 2 THEN v_cat_sn WHEN 3 THEN v_cat_be
                      WHEN 4 THEN v_cat_li WHEN 5 THEN v_cat_la WHEN 6 THEN v_cat_hi
                      WHEN 7 THEN v_cat_lz ELSE v_cat_ot END,
           s.pv, 0, 0, s.smin, s.per, 'ACTIVO'
    FROM tmp_cat_src s;

    INSERT INTO tmp_prod (id_producto, precio, costo_ref, peso, vida_dias, id_prov)
    SELECT p.id_producto, s.pv,
           round(s.pv * CASE WHEN s.cat = 4 THEN 0.78
                             WHEN s.cat = 5 THEN 0.72
                             ELSE 0.68 END, 4),
           s.peso, s.vida, s.prov
    FROM tmp_cat_src s JOIN producto p ON p.codigo_barras = s.codigo;

    -- Vínculo producto–proveedor (principal para todos; alterno para algunos)
    INSERT INTO producto_proveedor (id_producto, id_proveedor, precio_costo_ref)
    SELECT id_producto, id_prov, costo_ref FROM tmp_prod;
    INSERT INTO producto_proveedor (id_producto, id_proveedor, precio_costo_ref)
    SELECT tp.id_producto, 6, round(tp.costo_ref * 1.04, 4)
    FROM tmp_prod tp WHERE tp.id_prov = 1;      -- abarrotes: El Porteño como alterno

    -- ── Clientes (80, registro repartido en el tiempo) ──────────────────
    FOR i IN 1..80 LOOP
        DECLARE
            v_dni text := lpad((41000000 + i * 123457)::text, 8, '0');
            v_nom text := v_nombres[1 + (i * 7) % 25] || ' ' ||
                          v_apellidos[1 + (i * 11) % 25] || ' ' ||
                          v_apellidos[1 + (i * 13 + 5) % 25];
            v_desde date;
            v_hasta date := NULL;
            v_peso numeric;
            v_r numeric := random();
        BEGIN
            -- 15 clientes antiguos (previos al año simulado); el resto se
            -- registra a lo largo del año (algunos muy recientes → NUEVO).
            IF i <= 15 THEN
                v_desde := c_ini - pg_temp.ri(30, 380);
                IF pg_temp.prob(0.25) THEN               -- dejó de venir
                    v_hasta := c_ini + pg_temp.ri(60, 240);
                END IF;
            ELSE
                v_desde := c_ini + pg_temp.ri(0, (c_fin - c_ini));
            END IF;
            v_peso := CASE WHEN v_r < 0.50 THEN 0.4
                           WHEN v_r < 0.80 THEN 1.5
                           WHEN v_r < 0.93 THEN 4.0
                           ELSE 9.0 END;
            INSERT INTO cliente (dni, nombres_apellidos, fecha_registro, saldo_puntos, segmento)
            VALUES (v_dni, v_nom,
                    LEAST(v_desde, c_fin) + time '10:30' + (i || ' minutes')::interval,
                    0, 'NUEVO')
            RETURNING id_cliente INTO v_id;
            INSERT INTO tmp_cli VALUES (v_id, v_peso, LEAST(v_desde, c_fin), v_hasta);
        END;
    END LOOP;

    -- ── Promociones (histórico + vigente + programada) ──────────────────
    INSERT INTO promocion (nombre, tipo, id_categoria, cantidad_min, cantidad_paga,
                           porcentaje, fecha_inicio, fecha_fin, estado)
    SELECT p.nombre, p.tipo, p.cat, p.cmin, p.cpaga, p.pct, p.f1, p.f2,
           CASE WHEN CURRENT_DATE < p.f1 THEN 'PROGRAMADA'
                WHEN CURRENT_DATE > p.f2 THEN 'VENCIDA'
                ELSE 'VIGENTE' END
    FROM (VALUES
        ('3x2 en Snacks por Fiestas Patrias','COMBO',    v_cat_sn, 3, 2, NULL::numeric,
             DATE '2025-07-15', DATE '2025-07-31'),
        ('Descuento por volumen en Abarrotes','VOLUMEN', v_cat_ab, 6, NULL, 8.00,
             DATE '2025-10-01', DATE '2025-10-31'),
        ('Navidad Galax: Licores -12%','CATEGORIA',      v_cat_li, NULL, NULL, 12.00,
             DATE '2025-12-05', DATE '2025-12-31'),
        ('Verano refrescante: Bebidas -10%','CATEGORIA', v_cat_be, NULL, NULL, 10.00,
             DATE '2026-01-10', DATE '2026-02-28'),
        ('Aniversario Galax: Lácteos -15%','CATEGORIA',  v_cat_la, NULL, NULL, 15.00,
             DATE '2026-03-10', DATE '2026-03-24'),
        ('Fiestas Patrias: Snacks -10%','CATEGORIA',     v_cat_sn, NULL, NULL, 10.00,
             DATE '2026-07-01', DATE '2026-07-31'),
        ('Regreso a clases: Abarrotes -8%','CATEGORIA',  v_cat_ab, NULL, NULL, 8.00,
             DATE '2026-08-10', DATE '2026-08-31')
    ) AS p(nombre, tipo, cat, cmin, cpaga, pct, f1, f2);

    -- ── Metas de venta y presupuestos por período ───────────────────────
    v_mes := c_ini;
    WHILE v_mes <= c_fin LOOP
        v_per := to_char(v_mes, 'YYYY-MM');
        v_factor := CASE EXTRACT(MONTH FROM v_mes)::int
                        WHEN 1 THEN 0.95 WHEN 2 THEN 0.88 WHEN 3 THEN 1.05
                        WHEN 4 THEN 1.00 WHEN 5 THEN 1.00 WHEN 6 THEN 1.02
                        WHEN 7 THEN 1.12 WHEN 8 THEN 1.00 WHEN 9 THEN 1.00
                        WHEN 10 THEN 1.03 WHEN 11 THEN 1.00 ELSE 1.35 END;

        INSERT INTO meta_venta (periodo, alcance, id_categoria, id_cajero,
                                monto_objetivo, id_gerente, fecha_registro)
        VALUES (v_per, 'GLOBAL', NULL, NULL,
                round(33000 * v_factor * pg_temp.rn(0.96, 1.06), -2),
                v_gerente, v_mes + time '09:00');
        -- desde enero 2026 el gerente también fija meta por cajero
        IF EXTRACT(YEAR FROM v_mes)::int > EXTRACT(YEAR FROM c_ini)::int THEN
            INSERT INTO meta_venta (periodo, alcance, id_categoria, id_cajero,
                                    monto_objetivo, id_gerente, fecha_registro)
            VALUES (v_per, 'CAJERO', NULL, v_cajero,
                    round(30000 * v_factor, -2), v_gerente,
                    v_mes + time '09:05');
        END IF;
        -- meta por categoría en campañas de verano (dic/ene)
        IF EXTRACT(MONTH FROM v_mes)::int IN (12, 1) THEN
            INSERT INTO meta_venta (periodo, alcance, id_categoria, id_cajero,
                                    monto_objetivo, id_gerente, fecha_registro)
            VALUES (v_per, 'CATEGORIA', v_cat_be, NULL, 6000, v_gerente,
                    v_mes + time '09:10');
        END IF;

        INSERT INTO presupuesto (periodo, categoria, monto, id_gerente) VALUES
            (v_per, 'ALQUILER',  1800, v_gerente),
            (v_per, 'SERVICIOS',  750, v_gerente),
            (v_per, 'PERSONAL',  5800, v_gerente),
            (v_per, 'OTROS',      400, v_gerente);

        v_mes := (v_mes + interval '1 month')::date;
    END LOOP;
END $$;

-- ---------------------------------------------------------------------
-- 2) SIMULADOR DÍA A DÍA
--    Orden intradía (mantiene el kardex encadenado por timestamp):
--    06:30 emisión de OCs · 07:15–08:00 recepciones · 08:10–21:50 ventas ·
--    21:51–21:57 devoluciones y bajas · ~22:00 cierre de caja.
-- ---------------------------------------------------------------------
DO $$
DECLARE
    c_ini date; c_fin date;
    v_admin int; v_cajero int; v_gerente int;
    v_diego_hire date;                        -- día en que Rosa deja de operar y Diego entra
    v_cajero_dia int; v_cajero_dia_nom text;  -- cajero que atiende el register HOY
    v_umbral numeric := 1000.00;

    v_dia date; v_dow int; v_mes_idx int;
    v_factor numeric; v_base int; v_nventas int;
    v_lote_seq int := 0; v_lote_anio int := 0;
    v_recep_seq int := 0;   -- ordinal de recepción DENTRO del día (kardex cronológico)

    v_turno int; v_apertura timestamp; v_ult_op timestamp;
    v_efec numeric; v_dig numeric; v_reemb_efec numeric; v_reemb_dig numeric;
    v_nv int;

    v_horas time[]; v_h time; v_ts timestamp;
    r record; rl record; rp record; rr record;
    v_meses_es text[] := ARRAY['enero','febrero','marzo','abril','mayo','junio',
                               'julio','agosto','septiembre','octubre','noviembre','diciembre'];
BEGIN
    SELECT v_ini, v_fin INTO c_ini, c_fin FROM tmp_cfg;
    SELECT id_usuario INTO v_admin   FROM usuario WHERE usuario = 'admin';
    SELECT id_usuario INTO v_cajero  FROM usuario WHERE usuario = 'cajero01';
    SELECT id_usuario INTO v_gerente FROM usuario WHERE usuario = 'gerente_test';
    v_diego_hire := (c_ini + interval '8 months')::date;

    FOR d IN 0 .. (c_fin - c_ini) LOOP
        v_dia := c_ini + d;
        v_dow := EXTRACT(ISODOW FROM v_dia)::int;   -- 1=lun .. 7=dom
        v_mes_idx := (EXTRACT(YEAR FROM v_dia)::int - EXTRACT(YEAR FROM c_ini)::int) * 12
                   + EXTRACT(MONTH FROM v_dia)::int - EXTRACT(MONTH FROM c_ini)::int;
        v_recep_seq := 0;   -- reinicia el ordinal de recepciones del día

        -- ══ (a) COMPRAS: emisión de OCs (bootstrap el día 1; reposición lun/jue) ══
        IF d = 0 OR v_dow IN (1, 4) THEN
            FOR rp IN SELECT DISTINCT tp.id_prov FROM tmp_prod tp ORDER BY tp.id_prov LOOP
                DECLARE
                    v_oc int; v_total numeric := 0;
                    v_lineas int := 0; v_costo numeric;
                    v_aprob timestamp;
                    v_quien int; v_emision timestamp;
                    v_rechazar boolean := false;
                BEGIN
                    -- el bootstrap se emite de madrugada para preceder a su recepción
                    v_emision := v_dia + CASE WHEN d = 0 THEN time '06:30'
                                              ELSE time '08:00' END
                                       + (pg_temp.ri(0, 40) || ' min')::interval;
                    v_quien := CASE WHEN pg_temp.prob(0.7) THEN v_admin ELSE v_gerente END;

                    INSERT INTO orden_compra (id_proveedor, fecha_emision, total, estado, id_usuario_crea)
                    VALUES (rp.id_prov, v_emision, 0, 'BORRADOR', v_quien)
                    RETURNING id_orden INTO v_oc;

                    -- Líneas: bootstrap = todo el catálogo del proveedor;
                    -- reposición = productos bajo el umbral (perecibles solo lunes).
                    FOR r IN
                        SELECT tp.id_producto, tp.costo_ref, p.stock, p.stock_minimo, p.es_perecible
                        FROM tmp_prod tp JOIN producto p USING (id_producto)
                        WHERE tp.id_prov = rp.id_prov
                          AND ( d = 0
                                OR (p.stock < p.stock_minimo * 2
                                    AND (NOT p.es_perecible OR v_dow = 1)) )
                        ORDER BY tp.id_producto
                    LOOP
                        DECLARE
                            v_cant int := GREATEST(12, r.stock_minimo * 5 - r.stock);
                        BEGIN
                            v_cant := ((v_cant + 5) / 6) * 6;              -- múltiplo de 6
                            v_costo := round(r.costo_ref * pg_temp.rn(0.97, 1.05), 4);
                            INSERT INTO detalle_orden_compra
                                (id_orden, id_producto, cantidad, costo_unitario, cantidad_recibida)
                            VALUES (v_oc, r.id_producto, v_cant, v_costo, 0);
                            v_total := v_total + v_costo * v_cant;
                            v_lineas := v_lineas + 1;
                        END;
                    END LOOP;

                    IF v_lineas = 0 THEN
                        DELETE FROM orden_compra WHERE id_orden = v_oc;   -- nada que pedir
                        CONTINUE;
                    END IF;
                    v_total := round(v_total, 2);

                    -- Envío: umbral de aprobación (regla exacta de ComprasController)
                    IF v_total <= v_umbral THEN
                        UPDATE orden_compra SET total = v_total, estado = 'APROBADA',
                               id_gerente_aprueba = v_quien,
                               fecha_aprobacion = v_emision + interval '5 min',
                               observacion = 'Aprobación automática (total dentro del umbral)'
                        WHERE id_orden = v_oc;
                    ELSE
                        v_rechazar := (d > 0 AND pg_temp.prob(0.03));
                        IF v_rechazar THEN
                            UPDATE orden_compra SET total = v_total, estado = 'RECHAZADA',
                                   id_gerente_aprueba = v_gerente,
                                   fecha_aprobacion = v_emision + (pg_temp.ri(2, 6) || ' hours')::interval,
                                   observacion = 'Cantidad excesiva para la rotación actual; reformular el pedido'
                            WHERE id_orden = v_oc;
                        ELSE
                            v_aprob := v_emision + CASE WHEN d = 0 THEN interval '10 min'
                                                        ELSE (pg_temp.ri(1, 5) || ' hours')::interval END;
                            UPDATE orden_compra SET total = v_total, estado = 'APROBADA',
                                   id_gerente_aprueba = v_gerente, fecha_aprobacion = v_aprob,
                                   observacion = NULL
                            WHERE id_orden = v_oc;
                        END IF;
                    END IF;

                    -- Tras aprobar: 60% se marca ENVIADA (exportó el PDF) y se
                    -- programa la recepción (el bootstrap llega el mismo día).
                    IF NOT v_rechazar THEN
                        IF pg_temp.prob(0.6) THEN
                            UPDATE orden_compra SET estado = 'ENVIADA' WHERE id_orden = v_oc;
                        END IF;
                        INSERT INTO tmp_recep_prog
                        VALUES (v_oc,
                                CASE WHEN d = 0 THEN v_dia ELSE v_dia + pg_temp.ri(1, 3) END,
                                (d > 0 AND pg_temp.prob(0.10)));
                    END IF;
                END;
            END LOOP;
        END IF;

        -- Una OC anulada en el año (pedido duplicado, ~mes 5, un martes)
        IF v_mes_idx = 5 AND v_dow = 2 AND NOT EXISTS
             (SELECT 1 FROM orden_compra WHERE estado = 'ANULADA') THEN
            DECLARE v_oc int; v_costo numeric;
            BEGIN
                SELECT tp.id_producto, tp.costo_ref, tp.id_prov INTO r
                FROM tmp_prod tp ORDER BY random() LIMIT 1;
                v_costo := round(r.costo_ref, 4);
                INSERT INTO orden_compra (id_proveedor, fecha_emision, total, estado,
                                          id_usuario_crea, observacion)
                VALUES (r.id_prov, v_dia + time '11:20', round(v_costo * 24, 2), 'ANULADA',
                        v_admin, 'Anulada por admin: Pedido duplicado por error')
                RETURNING id_orden INTO v_oc;
                INSERT INTO detalle_orden_compra (id_orden, id_producto, cantidad, costo_unitario)
                VALUES (v_oc, r.id_producto, 24, v_costo);
            END;
        END IF;

        -- ══ (b) RECEPCIONES programadas para hoy (07:40–08:05) ══
        FOR rr IN SELECT * FROM tmp_recep_prog WHERE fecha = v_dia ORDER BY id_orden LOOP
            DECLARE
                v_rec int; v_monto numeric := 0;
                v_ts_rec timestamp;
                v_pend int; v_recibir int; v_idlote int;
                v_parcial_hecho boolean := false;
                v_prov_cond text; v_cxp int;
                v_todo boolean;
            BEGIN
                -- Timestamp de recepción MONÓTONO en el orden de proceso (id_orden):
                -- si dos OCs traen el mismo producto el mismo día, sus movimientos de
                -- INGRESO quedan en orden cronológico coherente con el kardex encadenado.
                v_recep_seq := v_recep_seq + 1;
                v_ts_rec := v_dia + time '07:15' + (LEAST(v_recep_seq, 30) * interval '90 sec');

                FOR rl IN
                    SELECT doc.id_detalle, doc.id_producto, doc.cantidad, doc.cantidad_recibida,
                           doc.costo_unitario, p.nombre, p.stock, p.costo_promedio,
                           p.es_perecible, tp.vida_dias
                    FROM detalle_orden_compra doc
                    JOIN producto p USING (id_producto)
                    JOIN tmp_prod tp USING (id_producto)
                    WHERE doc.id_orden = rr.id_orden
                      AND doc.cantidad_recibida < doc.cantidad
                    ORDER BY doc.id_detalle
                LOOP
                    v_pend := rl.cantidad - rl.cantidad_recibida;
                    -- en una recepción parcial, la primera línea llega incompleta
                    IF rr.parcial AND NOT v_parcial_hecho AND v_pend > 3 THEN
                        v_recibir := GREATEST(1, floor(v_pend * pg_temp.rn(0.6, 0.8))::int);
                        v_parcial_hecho := true;
                    ELSE
                        v_recibir := v_pend;
                    END IF;

                    -- cabecera (solo una vez, al encontrar la primera línea)
                    IF v_rec IS NULL THEN
                        INSERT INTO recepcion (id_orden, fecha_hora, id_usuario, observacion)
                        VALUES (rr.id_orden, v_ts_rec, v_admin,
                                CASE WHEN rr.parcial THEN 'Entrega parcial del proveedor' END)
                        RETURNING id_recepcion INTO v_rec;
                    END IF;

                    -- lote si es perecible (formato L-AAAA-NNN, correlativo anual)
                    v_idlote := NULL;
                    IF rl.es_perecible THEN
                        IF v_lote_anio <> EXTRACT(YEAR FROM v_dia)::int THEN
                            v_lote_anio := EXTRACT(YEAR FROM v_dia)::int;
                            v_lote_seq := 0;
                        END IF;
                        v_lote_seq := v_lote_seq + 1;
                        INSERT INTO lote (id_producto, numero_lote, fecha_vencimiento,
                                          stock_lote, costo_unitario, fecha_ingreso, estado)
                        VALUES (rl.id_producto,
                                'L-' || v_lote_anio || '-' || lpad(v_lote_seq::text, 3, '0'),
                                v_dia + GREATEST(3, round(rl.vida_dias * pg_temp.rn(0.7, 1.0))::int),
                                v_recibir, rl.costo_unitario, v_dia, 'ACTIVO')
                        RETURNING id_lote INTO v_idlote;
                    END IF;

                    INSERT INTO detalle_recepcion
                        (id_recepcion, id_producto, id_lote, cantidad_recibida, costo_unitario)
                    VALUES (v_rec, rl.id_producto, v_idlote, v_recibir, rl.costo_unitario);

                    UPDATE detalle_orden_compra
                       SET cantidad_recibida = cantidad_recibida + v_recibir
                     WHERE id_detalle = rl.id_detalle;

                    -- stock + costo promedio ponderado (InventarioController)
                    UPDATE producto SET
                        costo_promedio = CASE WHEN rl.costo_unitario > 0
                            THEN round((costo_promedio * stock + rl.costo_unitario * v_recibir)
                                       / (stock + v_recibir), 4)
                            ELSE costo_promedio END,
                        stock = stock + v_recibir
                    WHERE id_producto = rl.id_producto;

                    INSERT INTO movimiento_stock (id_producto, nombre_producto, tipo,
                        stock_anterior, stock_nuevo, precio_compra_unit,
                        id_usuario, nombre_usuario, fecha_hora, referencia)
                    VALUES (rl.id_producto, rl.nombre, 'INGRESO',
                            rl.stock, rl.stock + v_recibir, rl.costo_unitario,
                            v_admin, 'admin', v_ts_rec, 'OC-' || rr.id_orden);

                    v_monto := v_monto + rl.costo_unitario * v_recibir;
                END LOOP;

                IF v_rec IS NULL THEN
                    CONTINUE;   -- nada pendiente (no debería ocurrir)
                END IF;
                v_monto := round(v_monto, 2);

                -- estado de la OC según lo pendiente
                SELECT bool_and(doc.cantidad_recibida >= doc.cantidad) INTO v_todo
                FROM detalle_orden_compra doc WHERE doc.id_orden = rr.id_orden;
                UPDATE orden_compra
                   SET estado = CASE WHEN v_todo THEN 'RECIBIDA_TOTAL' ELSE 'RECIBIDA_PARCIAL' END
                 WHERE id_orden = rr.id_orden;
                IF NOT v_todo THEN   -- el resto llega en unos días
                    INSERT INTO tmp_recep_prog VALUES (rr.id_orden, v_dia + pg_temp.ri(2, 4), false);
                END IF;

                -- CxP por LO RECIBIDO (contado → pago EFECTIVO automático hoy)
                SELECT pr.condicion_pago INTO v_prov_cond
                FROM orden_compra oc JOIN proveedor pr USING (id_proveedor)
                WHERE oc.id_orden = rr.id_orden;

                IF v_monto > 0 THEN
                    INSERT INTO cuenta_por_pagar (id_orden, id_recepcion, monto, saldo,
                                                  fecha_emision, fecha_vencimiento, estado)
                    VALUES (rr.id_orden, v_rec, v_monto, v_monto, v_dia,
                            CASE WHEN v_prov_cond = 'CREDITO' THEN v_dia + 30 ELSE v_dia END,
                            'PENDIENTE')
                    RETURNING id_cxp INTO v_cxp;

                    IF v_prov_cond = 'CONTADO' THEN
                        INSERT INTO pago (id_cxp, monto, metodo, fecha, id_usuario)
                        VALUES (v_cxp, v_monto, 'EFECTIVO', v_dia, v_admin);
                        UPDATE cuenta_por_pagar SET saldo = 0, estado = 'PAGADA'
                         WHERE id_cxp = v_cxp;
                    ELSE
                        -- programar el pago del crédito (85% total, 10% en dos, 5% se atrasa)
                        IF pg_temp.prob(0.85) THEN
                            INSERT INTO tmp_pago_prog VALUES (v_cxp, v_dia + pg_temp.ri(18, 29), v_monto);
                        ELSIF pg_temp.prob(0.66) THEN
                            INSERT INTO tmp_pago_prog VALUES
                                (v_cxp, v_dia + pg_temp.ri(8, 14),  round(v_monto * 0.5, 2)),
                                (v_cxp, v_dia + pg_temp.ri(24, 29), v_monto - round(v_monto * 0.5, 2));
                        END IF;   -- sin programar = quedará PENDIENTE (morosa)
                    END IF;
                END IF;
            END;
        END LOOP;
        DELETE FROM tmp_recep_prog WHERE fecha = v_dia;

        -- ══ (c) PAGOS de CxP a crédito programados para hoy ══
        FOR rr IN SELECT * FROM tmp_pago_prog WHERE fecha = v_dia LOOP
            INSERT INTO pago (id_cxp, monto, metodo, fecha, id_usuario)
            VALUES (rr.id_cxp, rr.monto, 'TRANSFERENCIA', v_dia, v_admin);
            UPDATE cuenta_por_pagar
               SET saldo = round(saldo - rr.monto, 2),
                   estado = CASE WHEN round(saldo - rr.monto, 2) <= 0 THEN 'PAGADA' ELSE 'PARCIAL' END
             WHERE id_cxp = rr.id_cxp;
        END LOOP;
        DELETE FROM tmp_pago_prog WHERE fecha = v_dia;

        -- ══ (d) PLANILLA pendiente de pago (estado PAGADA + gasto PERSONAL) ══
        FOR rr IN SELECT * FROM tmp_plan_pago WHERE fecha = v_dia LOOP
            UPDATE planilla SET estado = 'PAGADA' WHERE id_planilla = rr.id_planilla;
            INSERT INTO gasto (categoria, monto, fecha, descripcion, id_usuario, fecha_registro)
            VALUES ('PERSONAL', rr.total, v_dia, 'Planilla ' || rr.periodo,
                    v_admin, v_dia + time '10:15');
        END LOOP;
        DELETE FROM tmp_plan_pago WHERE fecha = v_dia;

        -- ══ (e) APROBACIONES de evaluación programadas ══
        FOR rr IN SELECT * FROM tmp_eval_aprob WHERE fecha = v_dia LOOP
            UPDATE evaluacion
               SET estado = 'APROBADA', id_gerente_aprueba = v_gerente,
                   fecha_aprobacion = v_dia + time '11:30'
             WHERE id_evaluacion = rr.id_evaluacion;
        END LOOP;
        DELETE FROM tmp_eval_aprob WHERE fecha = v_dia;

        -- ══ (e2) ROTACIÓN DE PERSONAL: Rosa (cajero02) renuncia ══
        -- Al llegar el día de contratación de Diego, la ficha y la cuenta de
        -- Rosa quedan INACTIVAS (baja lógica). Desde aquí deja de marcar
        -- asistencia y no entra en la planilla; el roster ya la excluye de caja.
        IF v_dia = v_diego_hire THEN
            UPDATE empleado SET estado = 'INACTIVO'
             WHERE id_usuario = (SELECT id_usuario FROM usuario WHERE usuario = 'cajero02');
            UPDATE usuario SET estado = 'INACTIVO' WHERE usuario = 'cajero02';
        END IF;

        -- ══ (f) GASTOS operativos del día ══
        IF EXTRACT(DAY FROM v_dia)::int = 1 THEN
            INSERT INTO gasto (categoria, monto, fecha, descripcion, id_usuario, fecha_registro)
            VALUES ('ALQUILER', 1800, v_dia,
                    'Alquiler del local — ' || v_meses_es[EXTRACT(MONTH FROM v_dia)::int]
                        || ' ' || EXTRACT(YEAR FROM v_dia)::int,
                    v_admin, v_dia + time '09:20');
        ELSIF EXTRACT(DAY FROM v_dia)::int = 10 THEN
            INSERT INTO gasto (categoria, monto, fecha, descripcion, id_usuario, fecha_registro)
            VALUES ('SERVICIOS', pg_temp.rn(420, 560), v_dia, 'Recibo de luz Hidrandina',
                    v_admin, v_dia + time '12:40');
        ELSIF EXTRACT(DAY FROM v_dia)::int = 12 THEN
            INSERT INTO gasto (categoria, monto, fecha, descripcion, id_usuario, fecha_registro)
            VALUES ('SERVICIOS', pg_temp.rn(85, 130), v_dia, 'Recibo de agua Sedalib',
                    v_admin, v_dia + time '12:45');
        ELSIF EXTRACT(DAY FROM v_dia)::int = 14 THEN
            INSERT INTO gasto (categoria, monto, fecha, descripcion, id_usuario, fecha_registro)
            VALUES ('SERVICIOS', 139.90, v_dia, 'Internet y teléfono Movistar',
                    v_admin, v_dia + time '12:50');
        END IF;
        IF pg_temp.prob(0.06) THEN
            INSERT INTO gasto (categoria, monto, fecha, descripcion, id_usuario, fecha_registro)
            VALUES ('OTROS', pg_temp.rn(15, 120), v_dia,
                    (ARRAY['Bolsas y empaques','Útiles de limpieza del local',
                           'Mantenimiento de congeladora','Útiles de oficina',
                           'Recarga de extintor','Fumigación del local'])[pg_temp.ri(1, 6)],
                    v_admin, v_dia + time '16:30');
        END IF;

        -- ══ (g) ASISTENCIA (lunes a sábado) ══
        IF v_dow <= 6 THEN
            FOR r IN SELECT e.id_empleado FROM empleado e
                     WHERE e.estado = 'ACTIVO' AND e.fecha_ingreso <= v_dia
            LOOP
                DECLARE v_r numeric := random();
                BEGIN
                    IF v_r < 0.925 THEN
                        INSERT INTO asistencia (id_empleado, fecha, hora_entrada, hora_salida, estado)
                        VALUES (r.id_empleado, v_dia,
                                time '07:50' + (pg_temp.ri(0, 14) || ' min')::interval,
                                time '17:00' + (pg_temp.ri(0, 20) || ' min')::interval,
                                'PRESENTE');
                    ELSIF v_r < 0.97 THEN
                        INSERT INTO asistencia (id_empleado, fecha, hora_entrada, hora_salida, estado)
                        VALUES (r.id_empleado, v_dia,
                                time '08:12' + (pg_temp.ri(0, 35) || ' min')::interval,
                                time '17:00' + (pg_temp.ri(0, 20) || ' min')::interval,
                                'TARDANZA');
                    ELSE
                        INSERT INTO asistencia (id_empleado, fecha, estado)
                        VALUES (r.id_empleado, v_dia, 'AUSENTE');
                    END IF;
                END;
            END LOOP;
        END IF;

        -- ══ (h) EVALUACIONES de desempeño (12 ene → S2 anterior; 1 jul → S1) ══
        IF (EXTRACT(MONTH FROM v_dia)::int = 1 AND EXTRACT(DAY FROM v_dia)::int = 12)
           OR (EXTRACT(MONTH FROM v_dia)::int = 7 AND EXTRACT(DAY FROM v_dia)::int = 1) THEN
            DECLARE
                v_per_ev text; v_ev int; v_prom numeric; v_off int := 0;
            BEGIN
                IF EXTRACT(MONTH FROM v_dia)::int = 1 THEN
                    v_per_ev := (EXTRACT(YEAR FROM v_dia)::int - 1) || '-S2';
                ELSE
                    v_per_ev := EXTRACT(YEAR FROM v_dia)::int || '-S1';
                END IF;
                -- El Admin registra y el Gerente aprueba: ninguno de los dos se evalúa.
                FOR r IN SELECT e.id_empleado FROM empleado e
                         WHERE e.estado = 'ACTIVO' AND e.fecha_ingreso <= v_dia - 60
                           AND e.cargo NOT IN ('Gerente', 'Administrador')
                         ORDER BY e.id_empleado
                LOOP
                    -- 7 criterios con puntajes 3–5 (sesgo positivo)
                    INSERT INTO evaluacion (id_empleado, periodo, puntaje, comentarios,
                                            estado, id_evaluador, fecha_registro)
                    VALUES (r.id_empleado, v_per_ev, 3.00, 'Evaluación semestral ' || v_per_ev,
                            'PENDIENTE', v_admin,
                            v_dia + time '15:00' + (v_off || ' min')::interval)
                    RETURNING id_evaluacion INTO v_ev;

                    INSERT INTO detalle_evaluacion (id_evaluacion, criterio, puntaje)
                    SELECT v_ev, c, 3 + CASE WHEN random() < 0.15 THEN 0
                                             WHEN random() < 0.6 THEN 1 ELSE 2 END
                    FROM unnest(ARRAY['PUNTUALIDAD_ASISTENCIA','ATENCION_CLIENTE',
                        'TRABAJO_EQUIPO_ACTITUD','RESPONSABILIDAD_NORMAS',
                        'HONESTIDAD_INTEGRIDAD','MANEJO_INVENTARIO_ORDEN',
                        'EXACTITUD_CAJA']) AS c;

                    SELECT round(avg(puntaje), 2) INTO v_prom
                    FROM detalle_evaluacion WHERE id_evaluacion = v_ev;
                    UPDATE evaluacion SET puntaje = v_prom WHERE id_evaluacion = v_ev;

                    -- el gerente las va aprobando en los días siguientes; las que
                    -- caen después del fin simulado quedan PENDIENTE (bandeja viva)
                    INSERT INTO tmp_eval_aprob VALUES (v_ev, v_dia + 2 + v_off / 25);
                    v_off := v_off + 65;
                END LOOP;
            END;
        END IF;

        -- ══ (i) CAMBIOS DE PRECIO (día 10 de los meses 3, 6, 9 y 12 del rango) ══
        IF v_mes_idx IN (3, 6, 9, 12) AND EXTRACT(DAY FROM v_dia)::int = 10 THEN
            FOR r IN SELECT tp.id_producto, tp.precio, p.nombre, p.costo_promedio
                     FROM tmp_prod tp JOIN producto p USING (id_producto)
                     WHERE tp.peso >= 4 ORDER BY random() LIMIT 2
            LOOP
                DECLARE v_nuevo numeric := round(r.precio * pg_temp.rn(1.04, 1.09), 1);
                BEGIN
                    IF v_nuevo <= r.precio THEN v_nuevo := r.precio + 0.10; END IF;
                    INSERT INTO historial_precio (id_producto, nombre_producto,
                        pv_anterior, pv_nuevo, pc_anterior, pc_nuevo,
                        id_admin, nombre_admin, fecha_hora)
                    VALUES (r.id_producto, r.nombre, r.precio, v_nuevo,
                            r.costo_promedio, r.costo_promedio,
                            v_admin, 'admin', v_dia + time '10:00');
                    UPDATE producto SET precio_venta = v_nuevo WHERE id_producto = r.id_producto;
                    UPDATE tmp_prod SET precio = v_nuevo WHERE id_producto = r.id_producto;
                END;
            END LOOP;
        END IF;

        -- ══ (j) VENTAS del día (cerrado los domingos) ══
        v_turno := NULL; v_apertura := NULL; v_ult_op := NULL;
        v_efec := 0; v_dig := 0; v_reemb_efec := 0; v_reemb_dig := 0; v_nv := 0;

        IF v_dow <> 7 THEN
            -- cajero de turno del día: uno de los activos hoy (el register admite
            -- un solo turno abierto a la vez). Julio siempre está disponible.
            SELECT id_usuario, nombre_usuario INTO v_cajero_dia, v_cajero_dia_nom
            FROM tmp_cajeros
            WHERE activo_desde <= v_dia AND (activo_hasta IS NULL OR activo_hasta >= v_dia)
            ORDER BY random() LIMIT 1;

            v_factor := CASE EXTRACT(MONTH FROM v_dia)::int
                            WHEN 1 THEN 0.95 WHEN 2 THEN 0.88 WHEN 3 THEN 1.05
                            WHEN 4 THEN 1.00 WHEN 5 THEN 1.00 WHEN 6 THEN 1.02
                            WHEN 7 THEN 1.12 WHEN 8 THEN 1.00 WHEN 9 THEN 1.00
                            WHEN 10 THEN 1.03 WHEN 11 THEN 1.00 ELSE 1.35 END;
            v_base := CASE v_dow WHEN 5 THEN 104 WHEN 6 THEN 115 ELSE 82 END;
            v_nventas := GREATEST(5, round(v_base * v_factor * pg_temp.rn(0.88, 1.12))::int);

            -- horas del día, ordenadas, con picos al mediodía y al atardecer
            SELECT array_agg(h ORDER BY h) INTO v_horas
            FROM (
                SELECT CASE WHEN random() < 0.40
                            THEN time '11:30' + (floor(random() * 10800) || ' sec')::interval
                            WHEN random() < 0.55
                            THEN time '17:00' + (floor(random() * 12600) || ' sec')::interval
                            ELSE time '08:10' + (floor(random() * 49200) || ' sec')::interval
                       END AS h
                FROM generate_series(1, v_nventas)
            ) s;

            FOREACH v_h IN ARRAY v_horas LOOP
                DECLARE
                    v_venta int; v_cliente int := NULL;
                    v_bruto numeric := 0; v_total numeric;
                    v_metodo text; v_pagado numeric; v_vuelto numeric;
                    v_nitems int; v_usados int[] := '{}';
                    v_canje_pts int := 0; v_canje_soles numeric := 0;
                    v_saldo int; v_tid int; v_corr text;
                    v_rpay numeric;
                BEGIN
                    v_ts := v_dia + v_h;

                    -- turno: se abre con el primer cobro del día
                    IF v_turno IS NULL THEN
                        v_apertura := v_ts - (pg_temp.ri(3, 8) || ' min')::interval;
                        INSERT INTO turno (fecha_apertura, id_usuario_apertura, estado)
                        VALUES (v_apertura, v_cajero_dia, 'ABIERTO')
                        RETURNING id_turno INTO v_turno;
                    END IF;

                    -- cliente identificado (~25% de tickets)
                    IF pg_temp.prob(0.25) THEN
                        SELECT tc.id_cliente INTO v_cliente
                        FROM tmp_cli tc
                        WHERE tc.activo_desde <= v_dia
                          AND (tc.activo_hasta IS NULL OR tc.activo_hasta >= v_dia)
                        ORDER BY random() / tc.peso LIMIT 1;
                    END IF;

                    v_metodo := CASE WHEN random() < 0.55 THEN 'EFECTIVO'
                                     WHEN random() < 0.62 THEN 'YAPE' ELSE 'PLIN' END;

                    INSERT INTO venta (fecha_hora, id_cajero, id_turno, id_cliente,
                                       metodo_pago, total, estado)
                    VALUES (v_ts, v_cajero_dia, v_turno, v_cliente, v_metodo, 0, 'COBRADA')
                    RETURNING id_venta INTO v_venta;

                    -- ítems (1–4, sesgo a 1–2; sin repetir producto: el POS consolida)
                    v_nitems := 1 + floor(power(random(), 1.7) * 4)::int;
                    FOR k IN 1 .. v_nitems LOOP
                        DECLARE
                            v_cant int; v_desc numeric := 0; v_promo int := NULL;
                            v_sub numeric; v_vendible int; v_falta int; v_tomar int;
                            v_mejor numeric; v_stock_ant int;
                        BEGIN
                            SELECT tp.id_producto, tp.precio, p.nombre, p.stock,
                                   p.es_perecible, p.id_categoria
                              INTO r
                            FROM tmp_prod tp JOIN producto p USING (id_producto)
                            WHERE p.stock > 0
                              AND NOT (tp.id_producto = ANY (v_usados))
                            ORDER BY random() / tp.peso LIMIT 1;
                            IF r.id_producto IS NULL THEN EXIT; END IF;
                            v_usados := v_usados || r.id_producto;

                            v_cant := CASE WHEN r.precio < 3 THEN 1 + floor(power(random(), 2) * 4)::int
                                           WHEN r.precio >= 15 THEN 1
                                           ELSE 1 + floor(power(random(), 2) * 2)::int END;

                            -- promo vigente con mayor descuento (PromocionController)
                            SELECT max(CASE
                                     WHEN pm.tipo = 'CATEGORIA' AND pm.id_categoria = r.id_categoria
                                          THEN pm.porcentaje
                                     WHEN pm.tipo = 'VOLUMEN'
                                          AND (pm.id_categoria IS NULL OR pm.id_categoria = r.id_categoria)
                                          AND v_cant >= pm.cantidad_min
                                          THEN pm.porcentaje
                                     WHEN pm.tipo = 'COMBO' AND pm.id_categoria = r.id_categoria
                                          AND (v_cant / pm.cantidad_min) * (pm.cantidad_min - pm.cantidad_paga) > 0
                                          THEN round(((v_cant / pm.cantidad_min)
                                               * (pm.cantidad_min - pm.cantidad_paga))::numeric
                                               / v_cant * 100, 2)
                                     ELSE 0 END) INTO v_mejor
                            FROM promocion pm
                            WHERE v_dia BETWEEN pm.fecha_inicio AND pm.fecha_fin;

                            IF v_mejor IS NOT NULL AND v_mejor > 0 THEN
                                v_desc := v_mejor;
                                SELECT pm.id_promocion INTO v_promo
                                FROM promocion pm
                                WHERE v_dia BETWEEN pm.fecha_inicio AND pm.fecha_fin
                                  AND (CASE
                                     WHEN pm.tipo = 'CATEGORIA' AND pm.id_categoria = r.id_categoria
                                          THEN pm.porcentaje
                                     WHEN pm.tipo = 'VOLUMEN'
                                          AND (pm.id_categoria IS NULL OR pm.id_categoria = r.id_categoria)
                                          AND v_cant >= pm.cantidad_min
                                          THEN pm.porcentaje
                                     WHEN pm.tipo = 'COMBO' AND pm.id_categoria = r.id_categoria
                                          AND (v_cant / pm.cantidad_min) * (pm.cantidad_min - pm.cantidad_paga) > 0
                                          THEN round(((v_cant / pm.cantidad_min)
                                               * (pm.cantidad_min - pm.cantidad_paga))::numeric
                                               / v_cant * 100, 2)
                                     ELSE 0 END) = v_mejor
                                LIMIT 1;
                            END IF;

                            v_stock_ant := r.stock;

                            IF r.es_perecible THEN
                                -- FEFO: partir la línea por lote vendible (no vencido)
                                SELECT COALESCE(sum(l.stock_lote), 0)::int INTO v_vendible
                                FROM lote l
                                WHERE l.id_producto = r.id_producto AND l.estado = 'ACTIVO'
                                  AND l.stock_lote > 0 AND l.fecha_vencimiento >= v_dia;
                                v_cant := LEAST(v_cant, v_vendible);
                                IF v_cant <= 0 THEN CONTINUE; END IF;

                                v_falta := v_cant;
                                FOR rl IN SELECT l.id_lote, l.stock_lote FROM lote l
                                          WHERE l.id_producto = r.id_producto AND l.estado = 'ACTIVO'
                                            AND l.stock_lote > 0 AND l.fecha_vencimiento >= v_dia
                                          ORDER BY l.fecha_vencimiento, l.id_lote
                                LOOP
                                    EXIT WHEN v_falta <= 0;
                                    v_tomar := LEAST(v_falta, rl.stock_lote);
                                    INSERT INTO item_venta (id_venta, id_producto, id_lote,
                                        nombre_producto, cantidad, precio_unitario, descuento, id_promocion)
                                    VALUES (v_venta, r.id_producto, rl.id_lote,
                                            r.nombre, v_tomar, r.precio, v_desc, v_promo);
                                    UPDATE lote SET stock_lote = stock_lote - v_tomar,
                                           estado = CASE WHEN stock_lote - v_tomar <= 0
                                                         THEN 'AGOTADO' ELSE estado END
                                     WHERE id_lote = rl.id_lote;
                                    v_falta := v_falta - v_tomar;
                                END LOOP;
                            ELSE
                                v_cant := LEAST(v_cant, r.stock);
                                IF v_cant <= 0 THEN CONTINUE; END IF;
                                INSERT INTO item_venta (id_venta, id_producto, id_lote,
                                    nombre_producto, cantidad, precio_unitario, descuento, id_promocion)
                                VALUES (v_venta, r.id_producto, NULL,
                                        r.nombre, v_cant, r.precio, v_desc, v_promo);
                            END IF;

                            UPDATE producto SET stock = stock - v_cant
                             WHERE id_producto = r.id_producto;

                            INSERT INTO movimiento_stock (id_producto, nombre_producto, tipo,
                                stock_anterior, stock_nuevo, precio_compra_unit,
                                id_usuario, nombre_usuario, fecha_hora, referencia)
                            VALUES (r.id_producto, r.nombre, 'VENTA',
                                    v_stock_ant, v_stock_ant - v_cant, NULL,
                                    v_cajero_dia, v_cajero_dia_nom, v_ts, 'Venta #' || v_venta);

                            -- subtotal exacto del POS
                            v_sub := round(r.precio * v_cant
                                           * (1 - round(v_desc / 100.0, 4)), 2);
                            v_bruto := v_bruto + v_sub;
                        END;
                    END LOOP;

                    -- venta sin ítems posibles (stock agotado): se elimina el esqueleto
                    IF v_bruto <= 0 THEN
                        DELETE FROM venta WHERE id_venta = v_venta;
                        CONTINUE;
                    END IF;

                    -- canje de puntos (cliente con saldo ≥ 100; 100 pts = S/ 1)
                    IF v_cliente IS NOT NULL THEN
                        SELECT saldo_puntos INTO v_saldo FROM cliente WHERE id_cliente = v_cliente;
                        IF v_saldo >= 100 AND floor(v_bruto) >= 1 AND pg_temp.prob(0.10) THEN
                            v_canje_pts := 100 * pg_temp.ri(1, LEAST(v_saldo / 100, floor(v_bruto)::int));
                            v_canje_soles := round(v_canje_pts / 100.0, 2);
                        END IF;
                    END IF;

                    v_total := round(v_bruto - v_canje_soles, 2);
                    UPDATE venta SET total = v_total WHERE id_venta = v_venta;

                    -- ticket (correlativo = GLX + id, como TicketDAO con la tabla llena)
                    v_tid := nextval(pg_get_serial_sequence('ticket', 'id_ticket'));
                    v_corr := 'GLX-' || lpad(v_tid::text, 6, '0');
                    IF v_metodo = 'EFECTIVO' THEN
                        v_rpay := random();
                        v_pagado := CASE WHEN v_rpay < 0.45 THEN v_total
                                         WHEN v_rpay < 0.70 THEN ceil(v_total)
                                         WHEN v_rpay < 0.90 THEN ceil(v_total / 5) * 5
                                         ELSE ceil(v_total / 10) * 10 END;
                        v_vuelto := round(v_pagado - v_total, 2);
                    ELSE
                        v_pagado := v_total; v_vuelto := 0;
                    END IF;
                    INSERT INTO ticket (id_ticket, correlativo, id_venta, fecha_hora,
                                        total_cobrado, monto_pagado, vuelto, impreso)
                    VALUES (v_tid, v_corr, v_venta, v_ts, v_total, v_pagado, v_vuelto, true);

                    -- fidelización (canje primero, luego acumulación sobre lo cobrado)
                    IF v_cliente IS NOT NULL THEN
                        IF v_canje_pts > 0 THEN
                            UPDATE cliente SET saldo_puntos = saldo_puntos - v_canje_pts
                             WHERE id_cliente = v_cliente;
                            INSERT INTO movimiento_puntos (id_cliente, tipo, puntos,
                                equivalente_soles, id_venta, fecha_hora)
                            VALUES (v_cliente, 'CANJE', v_canje_pts, v_canje_soles, v_venta, v_ts);
                        END IF;
                        IF floor(v_total) >= 1 THEN
                            UPDATE cliente SET saldo_puntos = saldo_puntos + floor(v_total)::int
                             WHERE id_cliente = v_cliente;
                            INSERT INTO movimiento_puntos (id_cliente, tipo, puntos,
                                equivalente_soles, id_venta, fecha_hora)
                            VALUES (v_cliente, 'ACUMULA', floor(v_total)::int, 0, v_venta, v_ts);
                        END IF;
                    END IF;

                    IF v_metodo = 'EFECTIVO' THEN v_efec := v_efec + v_total;
                    ELSE v_dig := v_dig + v_total; END IF;
                    v_nv := v_nv + 1;
                    v_ult_op := v_ts;
                END;
            END LOOP;
        END IF;

        -- ══ (k) DEVOLUCIÓN ocasional (~1 cada 5–6 días, dentro del turno) ══
        IF v_turno IS NOT NULL AND pg_temp.prob(0.18) THEN
            DECLARE
                v_dev record; v_item record; v_monto numeric; v_tipo text;
                v_quien int; v_quien_nom text; v_ok boolean := true;
                v_ts_dev timestamp := v_dia + time '21:51';
                v_stock_ant int; v_falta int; v_tomar int;
            BEGIN
                SELECT v.id_venta, v.metodo_pago, t.correlativo INTO v_dev
                FROM venta v JOIN ticket t ON t.id_venta = v.id_venta
                WHERE v.estado = 'COBRADA'
                  AND v.fecha_hora >= (v_dia - 3) + time '00:00'
                  AND v.fecha_hora < v_ts_dev
                  AND NOT EXISTS (SELECT 1 FROM tmp_dev_hechas h WHERE h.id_venta = v.id_venta)
                ORDER BY random() LIMIT 1;

                IF v_dev.id_venta IS NOT NULL THEN
                    SELECT iv.id_producto, iv.nombre_producto, iv.precio_unitario, iv.descuento,
                           p.stock, p.es_perecible
                      INTO v_item
                    FROM item_venta iv JOIN producto p USING (id_producto)
                    WHERE iv.id_venta = v_dev.id_venta
                    ORDER BY iv.id_item LIMIT 1;

                    v_monto := round(v_item.precio_unitario
                                     * (1 - round(v_item.descuento / 100.0, 4)), 2);
                    v_tipo := CASE WHEN pg_temp.prob(0.30) THEN 'CAMBIO' ELSE 'REEMBOLSO' END;
                    IF v_tipo = 'CAMBIO' AND v_item.stock < 1 THEN v_tipo := 'REEMBOLSO'; END IF;
                    IF pg_temp.prob(0.6) THEN v_quien := v_admin;      v_quien_nom := 'admin';
                    ELSE                      v_quien := v_cajero_dia; v_quien_nom := v_cajero_dia_nom; END IF;

                    IF v_tipo = 'CAMBIO' AND v_item.es_perecible THEN
                        -- el cambio entrega unidades por FEFO; si no hay vendible → reembolso
                        SELECT COALESCE(sum(l.stock_lote), 0)::int > 0 INTO v_ok
                        FROM lote l WHERE l.id_producto = v_item.id_producto
                          AND l.estado = 'ACTIVO' AND l.stock_lote > 0
                          AND l.fecha_vencimiento >= v_dia;
                        IF NOT v_ok THEN v_tipo := 'REEMBOLSO'; END IF;
                    END IF;

                    INSERT INTO devolucion (id_venta_original, correlativo_ticket, id_producto,
                        nombre_producto, cantidad, monto_devolver, tipo_resolucion, motivo,
                        id_admin, nombre_admin, fecha_hora)
                    VALUES (v_dev.id_venta, v_dev.correlativo, v_item.id_producto,
                            v_item.nombre_producto, 1, v_monto, v_tipo,
                            (ARRAY['Producto en mal estado','No era lo que esperaba',
                                   'Empaque dañado','Producto equivocado'])[pg_temp.ri(1, 4)],
                            v_quien, v_quien_nom, v_ts_dev);
                    INSERT INTO tmp_dev_hechas VALUES (v_dev.id_venta);

                    v_stock_ant := v_item.stock;
                    IF v_tipo = 'CAMBIO' THEN
                        IF v_item.es_perecible THEN
                            v_falta := 1;
                            FOR rl IN SELECT l.id_lote, l.stock_lote FROM lote l
                                      WHERE l.id_producto = v_item.id_producto
                                        AND l.estado = 'ACTIVO' AND l.stock_lote > 0
                                        AND l.fecha_vencimiento >= v_dia
                                      ORDER BY l.fecha_vencimiento, l.id_lote
                            LOOP
                                EXIT WHEN v_falta <= 0;
                                v_tomar := LEAST(v_falta, rl.stock_lote);
                                UPDATE lote SET stock_lote = stock_lote - v_tomar,
                                       estado = CASE WHEN stock_lote - v_tomar <= 0
                                                     THEN 'AGOTADO' ELSE estado END
                                 WHERE id_lote = rl.id_lote;
                                v_falta := v_falta - v_tomar;
                            END LOOP;
                        END IF;
                        UPDATE producto SET stock = stock - 1
                         WHERE id_producto = v_item.id_producto;
                        INSERT INTO movimiento_stock (id_producto, nombre_producto, tipo,
                            stock_anterior, stock_nuevo, precio_compra_unit,
                            id_usuario, nombre_usuario, fecha_hora, referencia)
                        VALUES (v_item.id_producto, v_item.nombre_producto, 'VENTA',
                                v_stock_ant, v_stock_ant - 1, NULL,
                                v_quien, v_quien_nom, v_ts_dev,
                                'Cambio ticket ' || v_dev.correlativo);
                    ELSE
                        INSERT INTO movimiento_stock (id_producto, nombre_producto, tipo,
                            stock_anterior, stock_nuevo, precio_compra_unit,
                            id_usuario, nombre_usuario, fecha_hora, referencia)
                        VALUES (v_item.id_producto, v_item.nombre_producto, 'DEVOLUCION',
                                v_stock_ant, v_stock_ant, NULL,
                                v_quien, v_quien_nom, v_ts_dev,
                                'Reembolso ticket ' || v_dev.correlativo || ' (producto retenido)');
                        -- el reembolso sale de la caja del turno EN CURSO (CajaController)
                        IF v_dev.metodo_pago = 'EFECTIVO' THEN
                            v_reemb_efec := v_reemb_efec + v_monto;
                        ELSE
                            v_reemb_dig := v_reemb_dig + v_monto;
                        END IF;
                        v_ult_op := v_ts_dev;
                    END IF;
                END IF;
            END;
        END IF;

        -- ══ (l) BAJAS: vencidos (lunes) + merma/daño ocasional (fin del día) ══
        IF v_dow = 1 THEN
            FOR rl IN
                SELECT l.id_lote, l.id_producto, l.stock_lote, p.nombre, p.costo_promedio
                FROM lote l JOIN producto p USING (id_producto)
                WHERE l.estado = 'ACTIVO' AND l.stock_lote > 0 AND l.fecha_vencimiento < v_dia
                ORDER BY l.id_lote
            LOOP
                DECLARE v_stk int;
                BEGIN
                    -- stock releído: puede haber otra baja del mismo producto hoy
                    SELECT stock INTO v_stk FROM producto WHERE id_producto = rl.id_producto;
                    INSERT INTO baja_inventario (id_producto, id_lote, nombre_producto, cantidad,
                        motivo, costo_unitario, id_responsable, nombre_responsable, fecha_hora)
                    VALUES (rl.id_producto, rl.id_lote, rl.nombre, rl.stock_lote, 'VENCIDO',
                            rl.costo_promedio, v_admin, 'admin', v_dia + time '21:53');
                    UPDATE lote SET stock_lote = 0, estado = 'AGOTADO' WHERE id_lote = rl.id_lote;
                    UPDATE producto SET stock = stock - rl.stock_lote
                     WHERE id_producto = rl.id_producto;
                    INSERT INTO movimiento_stock (id_producto, nombre_producto, tipo,
                        stock_anterior, stock_nuevo, precio_compra_unit,
                        id_usuario, nombre_usuario, fecha_hora, referencia)
                    VALUES (rl.id_producto, rl.nombre, 'BAJA',
                            v_stk, v_stk - rl.stock_lote, NULL,
                            v_admin, 'admin', v_dia + time '21:53', 'BAJA-VENCIDO');
                END;
            END LOOP;
        END IF;

        IF pg_temp.prob(0.06) THEN
            DECLARE
                v_motivo text := CASE WHEN pg_temp.prob(0.6) THEN 'MERMA' ELSE 'DANADO' END;
                v_cant int; v_idlote int := NULL; v_lote_stock int;
            BEGIN
                SELECT tp.id_producto, p.nombre, p.stock, p.costo_promedio, p.es_perecible
                  INTO r
                FROM tmp_prod tp JOIN producto p USING (id_producto)
                WHERE p.stock > 0 ORDER BY random() LIMIT 1;
                IF r.id_producto IS NOT NULL THEN
                    v_cant := LEAST(pg_temp.ri(1, 3), r.stock);
                    IF r.es_perecible THEN
                        SELECT l.id_lote, l.stock_lote INTO v_idlote, v_lote_stock
                        FROM lote l
                        WHERE l.id_producto = r.id_producto AND l.estado = 'ACTIVO'
                          AND l.stock_lote > 0 AND l.fecha_vencimiento >= v_dia
                        ORDER BY l.fecha_vencimiento LIMIT 1;
                        IF v_idlote IS NULL THEN v_cant := 0;   -- sin lote válido: no hay baja
                        ELSE v_cant := LEAST(v_cant, v_lote_stock); END IF;
                    END IF;
                    IF v_cant > 0 THEN
                        INSERT INTO baja_inventario (id_producto, id_lote, nombre_producto,
                            cantidad, motivo, costo_unitario, id_responsable,
                            nombre_responsable, fecha_hora)
                        VALUES (r.id_producto, v_idlote, r.nombre, v_cant, v_motivo,
                                r.costo_promedio, v_admin, 'admin', v_dia + time '21:55');
                        IF v_idlote IS NOT NULL THEN
                            UPDATE lote SET stock_lote = stock_lote - v_cant,
                                   estado = CASE WHEN stock_lote - v_cant <= 0
                                                 THEN 'AGOTADO' ELSE estado END
                             WHERE id_lote = v_idlote;
                        END IF;
                        UPDATE producto SET stock = stock - v_cant
                         WHERE id_producto = r.id_producto;
                        INSERT INTO movimiento_stock (id_producto, nombre_producto, tipo,
                            stock_anterior, stock_nuevo, precio_compra_unit,
                            id_usuario, nombre_usuario, fecha_hora, referencia)
                        VALUES (r.id_producto, r.nombre, 'BAJA',
                                r.stock, r.stock - v_cant, NULL,
                                v_admin, 'admin', v_dia + time '21:55', 'BAJA-' || v_motivo);
                    END IF;
                END IF;
            END;
        END IF;

        -- ══ (m) CIERRE DE CAJA (regla exacta de CajaController.cerrarCaja) ══
        IF v_turno IS NOT NULL THEN
            DECLARE
                v_neto_e numeric := round(v_efec - v_reemb_efec, 2);
                v_neto_d numeric := round(v_dig - v_reemb_dig, 2);
                v_contado numeric; v_dif numeric;
            BEGIN
                IF pg_temp.prob(0.12) THEN
                    v_contado := GREATEST(0, round(v_neto_e
                        + (CASE WHEN pg_temp.prob(0.5) THEN -1 ELSE 1 END) * pg_temp.rn(0.10, 15), 2));
                ELSE
                    v_contado := v_neto_e;
                END IF;
                v_dif := round(v_contado - v_neto_e, 2);
                UPDATE turno SET
                    fecha_cierre = v_dia + time '21:58' + (pg_temp.ri(0, 12) || ' min')::interval,
                    id_usuario_cierre = v_cajero_dia,
                    total_efectivo_calc = v_neto_e,
                    total_digital_calc = v_neto_d,
                    total_efectivo_contado = v_contado,
                    diferencia = v_dif,
                    num_ventas = v_nv,
                    estado = CASE WHEN abs(v_dif) < 0.005 THEN 'CERRADO' ELSE 'CON_DIFERENCIA' END,
                    observaciones = CASE WHEN abs(v_dif) >= 0.005
                                         THEN 'Diferencia detectada en arqueo' END
                WHERE id_turno = v_turno;
            END;
        END IF;

        -- ══ (n) FIN DE MES: planilla del período (se paga el día 2 del siguiente) ══
        IF v_dia = (date_trunc('month', v_dia) + interval '1 month - 1 day')::date THEN
            DECLARE
                v_pl_per char(7) := to_char(v_dia, 'YYYY-MM');
                v_plan int; v_tot numeric := 0;
                v_dias int; v_neto numeric;
            BEGIN
                INSERT INTO planilla (periodo, fecha_generacion, total_neto, estado, id_usuario)
                VALUES (v_pl_per, v_dia + time '18:30', 0, 'CALCULADA', v_admin)
                RETURNING id_planilla INTO v_plan;

                FOR r IN SELECT e.id_empleado, e.remuneracion_base FROM empleado e
                         WHERE e.estado = 'ACTIVO' AND e.fecha_ingreso <= v_dia
                         ORDER BY e.id_empleado
                LOOP
                    SELECT LEAST(count(*), 26)::int INTO v_dias
                    FROM asistencia a
                    WHERE a.id_empleado = r.id_empleado
                      AND to_char(a.fecha, 'YYYY-MM') = v_pl_per
                      AND a.estado IN ('PRESENTE', 'TARDANZA');
                    v_neto := round(r.remuneracion_base * v_dias / 26.0, 2);
                    INSERT INTO detalle_planilla (id_planilla, id_empleado, sueldo_base,
                        dias_asistidos, descuentos, adicionales, neto)
                    VALUES (v_plan, r.id_empleado, r.remuneracion_base, v_dias, 0, 0, v_neto);
                    v_tot := v_tot + v_neto;
                END LOOP;

                UPDATE planilla SET total_neto = v_tot WHERE id_planilla = v_plan;
                INSERT INTO tmp_plan_pago VALUES (v_plan, v_dia + 2, v_pl_per, v_tot);
            END;
        END IF;
    END LOOP;

    -- ── Bandeja viva: una OC reciente queda pendiente de aprobación y otra en
    --    borrador (emitidas en los últimos días, sin recepción). ──────────────
    DECLARE
        v_oc int; v_costo numeric; v_total numeric := 0;
    BEGIN
        -- pendiente de aprobación (supera el umbral)
        INSERT INTO orden_compra (id_proveedor, fecha_emision, total, estado, id_usuario_crea)
        VALUES (1, c_fin + time '17:10', 0, 'PENDIENTE_APROBACION', v_admin)
        RETURNING id_orden INTO v_oc;
        FOR r IN SELECT tp.id_producto, tp.costo_ref FROM tmp_prod tp
                 WHERE tp.id_prov = 1 ORDER BY tp.id_producto LIMIT 5
        LOOP
            v_costo := round(r.costo_ref, 4);
            INSERT INTO detalle_orden_compra (id_orden, id_producto, cantidad, costo_unitario)
            VALUES (v_oc, r.id_producto, 90, v_costo);
            v_total := v_total + v_costo * 90;
        END LOOP;
        UPDATE orden_compra SET total = round(v_total, 2) WHERE id_orden = v_oc;

        -- borrador a medio armar
        v_total := 0;
        INSERT INTO orden_compra (id_proveedor, fecha_emision, total, estado, id_usuario_crea)
        VALUES (4, c_fin + time '18:05', 0, 'BORRADOR', v_admin)
        RETURNING id_orden INTO v_oc;
        FOR r IN SELECT tp.id_producto, tp.costo_ref FROM tmp_prod tp
                 WHERE tp.id_prov = 4 ORDER BY tp.id_producto LIMIT 3
        LOOP
            v_costo := round(r.costo_ref, 4);
            INSERT INTO detalle_orden_compra (id_orden, id_producto, cantidad, costo_unitario)
            VALUES (v_oc, r.id_producto, 36, v_costo);
            v_total := v_total + v_costo * 36;
        END LOOP;
        UPDATE orden_compra SET total = round(v_total, 2) WHERE id_orden = v_oc;
    END;
END $$;

-- ---------------------------------------------------------------------
-- 3) CIERRE: estados derivados y reclasificación de segmentos
-- ---------------------------------------------------------------------
SET client_min_messages = NOTICE;   -- que el resumen final sí se vea

DO $$
DECLARE
    v_pref_c int; v_pref_m numeric; v_rec_c int; v_rec_m numeric;
    v_dias int;
    r record;
    v_seg text;
BEGIN
    -- lotes: los que quedaron en 0 → AGOTADO; vencidos con stock → VENCIDO
    UPDATE lote SET estado = 'AGOTADO' WHERE stock_lote = 0 AND estado = 'ACTIVO';
    UPDATE lote SET estado = 'VENCIDO'
     WHERE stock_lote > 0 AND estado = 'ACTIVO' AND fecha_vencimiento < CURRENT_DATE;

    -- segmentos (regla de SegmentoController: compras O monto, mayor prioridad primero)
    SELECT valor::int INTO v_dias FROM parametro WHERE clave = 'segmento_periodo_dias';
    SELECT min_compras, min_monto INTO v_pref_c, v_pref_m FROM segmento WHERE nombre = 'PREFERENTE';
    SELECT min_compras, min_monto INTO v_rec_c,  v_rec_m  FROM segmento WHERE nombre = 'RECURRENTE';

    FOR r IN
        SELECT c.id_cliente,
               count(v.id_venta)               AS compras,
               COALESCE(sum(v.total), 0)       AS monto
        FROM cliente c
        LEFT JOIN venta v ON v.id_cliente = c.id_cliente
             AND v.estado = 'COBRADA'
             AND v.fecha_hora >= CURRENT_DATE - v_dias
        GROUP BY c.id_cliente
    LOOP
        v_seg := CASE
            WHEN (v_pref_c > 0 AND r.compras >= v_pref_c)
                 OR (v_pref_m > 0 AND r.monto >= v_pref_m) THEN 'PREFERENTE'
            WHEN (v_rec_c > 0 AND r.compras >= v_rec_c)
                 OR (v_rec_m > 0 AND r.monto >= v_rec_m)   THEN 'RECURRENTE'
            ELSE 'NUEVO' END;
        UPDATE cliente SET segmento = v_seg WHERE id_cliente = r.id_cliente;
    END LOOP;

    -- resumen
    RAISE NOTICE '── Semilla histórica generada ──────────────────────────';
    RAISE NOTICE 'ventas: % · items: % · tickets: % · turnos: %',
        (SELECT count(*) FROM venta), (SELECT count(*) FROM item_venta),
        (SELECT count(*) FROM ticket), (SELECT count(*) FROM turno);
    RAISE NOTICE 'OCs: % · recepciones: % · CxP: % · pagos: %',
        (SELECT count(*) FROM orden_compra), (SELECT count(*) FROM recepcion),
        (SELECT count(*) FROM cuenta_por_pagar), (SELECT count(*) FROM pago);
    RAISE NOTICE 'lotes: % · movs stock: % · bajas: % · devoluciones: %',
        (SELECT count(*) FROM lote), (SELECT count(*) FROM movimiento_stock),
        (SELECT count(*) FROM baja_inventario), (SELECT count(*) FROM devolucion);
    RAISE NOTICE 'gastos: % · planillas: % · asistencias: % · evaluaciones: %',
        (SELECT count(*) FROM gasto), (SELECT count(*) FROM planilla),
        (SELECT count(*) FROM asistencia), (SELECT count(*) FROM evaluacion);
    RAISE NOTICE 'clientes: % · movs puntos: % · venta total del año: S/ %',
        (SELECT count(*) FROM cliente), (SELECT count(*) FROM movimiento_puntos),
        (SELECT round(sum(total), 2) FROM venta WHERE estado = 'COBRADA');
    RAISE NOTICE 'empleados: % (activos %) · cajeros que operaron caja: %',
        (SELECT count(*) FROM empleado),
        (SELECT count(*) FROM empleado WHERE estado = 'ACTIVO'),
        (SELECT count(DISTINCT id_cajero) FROM venta WHERE estado = 'COBRADA');
END $$;

COMMIT;

ANALYZE;
