# Proyecto: ERP Galax (migración desde TPS)

## Qué es esto
Sistema para el minimarket "Galax" (Trujillo, Perú), frente a la UPAO.
Partimos de un TPS terminado y lo HACEMOS CRECER hasta convertirlo en el ERP:
**un solo sistema, no dos** (Camino A). El TPS es la base que evoluciona in-place
(se modifica y se reconecta a la BD; no se desecha). Curso: Sistemas Empresariales
(UPAO), docente Elías Santa Cruz.

## Tu rol
Actúa como Senior Software Architect y desarrollador full-stack. Explica
decisiones de diseño con criterio, propón antes de ejecutar cambios grandes,
y comenta en español la lógica de los métodos complejos.

## Estado actual
- El TPS está TERMINADO y es la línea base. Sus simplificaciones (p. ej. el cajero
  aplica descuentos sin PIN) son decisiones deliberadas, NO defectos: no las
  "corrijas" salvo donde un RF las extienda explícitamente. En el Camino A el TPS
  SÍ se modifica para hacerlo crecer (reconectarlo a la BD y sumarle módulos).
- **Base de datos del ERP: DISEÑADA, IMPLEMENTADA y POBLADA.** 34 tablas + 1 vista
  en PostgreSQL 15.3 (Docker, host 5433; db galax_erp, user galax/galax123).
  ER conceptual → lógico (docs/Modelo_Datos_ERP.md) → físico (sql/esquema.sql) →
  modelo presentable (sql/galax_erp.dbml). Cubre los 20 RF (5 Must + 9 Should +
  6 Could). Convenciones: español snake_case, SERIAL, DECIMAL, borrado lógico,
  categoria como tabla, 3 roles, empleado separado de usuario.
- **Datos del TPS YA migrados** (.txt → BD) y verificados con totales de control.
  El migrador de un solo uso y los .txt fuente ya se retiraron; la semilla de datos
  vive ahora en `sql/datos.sql` (dump reproducible que Docker carga al crear el volumen).
- **Código — Fase A HECHA y verificada** (repo Git, rama main). En galax.erp.*:
  `persistencia` (ConnectionManager, BaseDAO con transacción ACID,
  PersistenciaException), `dominio` (34 POJOs con BigDecimal y validaciones en
  setters, espejo del esquema), DAOs de inserción (migración).
- **Interfaces:** 43 mockups HTML en /docs/mockups (espejo 1:1 para Swing) +
  index.html. Diseño cerrado (marco RBAC de 3 niveles, dashboards, las 7 Must y
  los Should/Could por módulo).
- **Estado:** los 5 módulos del ERP (M0–M5) están implementados sobre la BD
  (Ventas/CRM + POS, Inventario, Compras, Finanzas, RR.HH.) con navegación RBAC
  por pestañas. El proyecto está en fase de **pruebas y pulido**.

## Arquitectura y reglas de oro
- **Camino A (cómo crece el sistema):** el TPS evoluciona in-place hacia el ERP —
  UN solo programa, UNA sola BD. Las clases del TPS SE MODIFICAN para reconectarlas
  a PostgreSQL; los módulos nuevos se añaden. La capa ERP vive en el sub-paquete
  `galax.erp.*` (dominio en BigDecimal + persistencia JDBC). Las entidades viejas
  del TPS (`galax.model.entities`, double sobre archivos) YA se jubilaron: la
  migración terminó y se eliminaron junto con `FileManager` y el migrador. Queda
  vivo en `galax.*` solo lo compartido (entry point `galax.Main` y `galax.util`).
- **Patrón MVC estricto** (igual que el TPS; se mantiene al crecer). En la capa ERP
  se materializa así: **Modelo** = `galax.erp.dominio` (entidades/POJOs en BigDecimal)
  + `galax.erp.persistencia` (acceso a datos, patrón DAO sobre JDBC); **Vista** =
  `galax.erp.vista` (Swing); **Controlador** = `galax.erp.controlador` (lógica de
  negocio, orquesta DAO ↔ vista). La lógica nunca vive en la vista.
- Vista: Java Swing (reutilizar GalaxTheme + FlatLaf como fuente única de estilo).
- ERP: la persistencia es PostgreSQL (ya no archivos). Motivos (del informe AS-IS):
  falta de rollback, precisión de punto flotante en montos, búsqueda O(N),
  concurrencia y reescritura de archivos.
- En el ERP los montos van en DECIMAL (no double). Operaciones que tocan
  varias tablas (cobro, recepción de compra) deben ser transaccionales (ACID).
- Validaciones rigurosas en los setters de los modelos. Manejo de errores
  con try-catch en archivos y operaciones críticas.
- Login con tokenización: las operaciones críticas validan token.

## Roles del ERP
Cajero (operación de caja), Administrador (configuración y gestión) y
Gerente (supervisión y decisión: aprueba órdenes de compra sobre umbral,
define metas de venta y presupuesto, revisa evaluación de desempeño).

## Módulos del ERP (5 evaluados + Dashboard como plus)
Ventas/CRM · Inventario/Almacén · Compras/Aprovisionamiento ·
Finanzas/Contabilidad · Recursos Humanos.
Los 20 requerimientos funcionales (RF) y las 20 historias de usuario (HU)
son la fuente de verdad de qué construir. Implementa primero los "Must".

## Estructura del repositorio
- /galax-tps  → código Java (MVC) del ERP en `galax.erp.*` (dominio BigDecimal +
                persistencia JDBC); el entry point y utilidades compartidas en
                `galax.*` (Main, util). Jars en /galax-tps/lib (FlatLaf, driver
                PostgreSQL, XChart, Ikonli, OpenPDF + Apache POI para los reportes
                PDF/Excel); compilados en /galax-tps/out (ignorados por Git).
- /sql        → esquema PostgreSQL (esquema.sql: estructura + seeds de config),
                semilla de datos de prueba (datos.sql: dump reproducible) y modelo
                para dbdiagram.io (galax_erp.dbml).
- /docs       → 20 RF, 20 HU, modelo de datos y el mapa de pantallas.
- /docs/mockups → mockups HTML de las interfaces (espejo para Swing) + index.html.
- docker-compose.yml → Postgres 15.3 en Docker para correr la BD localmente.
- /.claude    → configuración de Claude Code.

## Documentos de referencia (léelos cuando sea relevante)
- docs/Requerimientos_Funcionales.md → los 20 RF (versión con rol Gerente) y RNF.
- docs/Historias_Usuario.md → las 20 historias de usuario, trazables 1:1 con los RF.
- docs/Modelo_Datos_ERP.md → diccionario de datos del ERP (esquema lógico) y
  las convenciones de diseño de la BD. Fuente de verdad del modelo de datos.
- sql/esquema.sql → DDL físico ejecutable (PostgreSQL), espejo del diccionario;
  sql/datos.sql → semilla de datos de prueba (dump que reconstruye la BD poblada).
- docs/Mapa_Pantallas_ERP.md → inventario de pantallas por módulo, rol y prioridad.
- docs/mockups/ → los mockups HTML (espejo 1:1 para Swing) + index.html.

## Cómo levantar
- BD: `docker compose up -d` (Postgres 15.3, host 5433; en un clon nuevo el dump
  `sql/datos.sql` la deja poblada). La app Swing se ejecuta desde VS Code.

## Cómo trabajamos
- Una sesión de Claude Code por módulo o tarea grande.
- Antes de un cambio amplio: propón un plan corto y espera mi visto bueno.
- Cada pantalla se cobra contra su mockup, los criterios del RF y el esquema físico
  (sql/esquema.sql); no inventes campos que no estén en la BD ni en el POJO.
- No reintroduzcas como "mejoras" las simplificaciones deliberadas del TPS.
- Camino A: por cada módulo se hace vista + lógica + persistencia JUNTAS (no
  cascarón aparte). Reconectar lo existente del TPS preservando su lógica probada
  (vuelto, arqueo, consolidación de ítems); operaciones multi-tabla (cobro,
  recepción) transaccionales (BaseDAO.enTransaccion).