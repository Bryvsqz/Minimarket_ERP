# Arquitectura del ERP Galax

> Documento de referencia para entender cómo está construido el sistema: qué hace
> cada parte, cómo fluye una sesión de uso típica, y dónde vive la lógica de los
> dos componentes menos evidentes a simple vista — la generación de documentos
> (PDF/Excel) y la integración con APIs externas (RENIEC/SUNAT, Nubefact).
> Pensado tanto para quien va a presentar el proyecto como para quien lo vea
> por primera vez.

---

## 1. Qué es Galax ERP

Galax es el sistema de gestión del minimarket "Galax" (Trujillo, frente a la
UPAO). El proyecto partió de un **TPS** (Terminal Punto de Venta) ya terminado
— caja, cobro, inventario básico — y lo hizo **crecer hasta convertirlo en un
ERP completo**, sin separar ambos en sistemas distintos: es **un solo programa,
una sola base de datos**, en el que el TPS original quedó como la pieza de caja
(el Punto de Venta) dentro de un sistema mucho más grande.

El ERP cubre cinco áreas de negocio (**módulos**) más un dashboard general de
supervisión:

| Módulo | Qué resuelve |
|---|---|
| **Ventas / CRM** | El punto de venta del cajero, la relación con clientes, promociones, puntos de fidelización y metas de venta. |
| **Inventario / Almacén** | Catálogo de productos, lotes con vencimiento (FEFO), valorización del stock, bajas y sugerencias de reposición. |
| **Compras / Aprovisionamiento** | Proveedores, órdenes de compra (con aprobación gerencial), recepción de mercadería y cuentas por pagar. |
| **Finanzas / Contabilidad** | Estado de resultados, gastos, flujo de caja, presupuesto y reportes contables/fiscales derivados. |
| **Recursos Humanos** | Empleados, asistencia, planilla y evaluación de desempeño. |

Tres roles usan el sistema: **Cajero** (opera la caja), **Administrador**
(configura y gestiona cada módulo) y **Gerente** (supervisa y toma decisiones:
aprueba compras grandes, define metas y presupuesto, aprueba evaluaciones). El
Gerente es, en la práctica, un superconjunto del Administrador: ve y puede
hacer todo lo que el Administrador hace, más sus decisiones exclusivas.

---

## 2. Flujo general del sistema

Así es una sesión típica, de principio a fin:

```
 java galax.Main
        │
        ├─ 1. Aplica el tema visual (GalaxTheme + FlatLaf)
        ├─ 2. Verifica que la base de datos responda (si no, avisa y no arranca)
        └─ 3. Abre LoginView
                  │
                  │  usuario + contraseña → AuthController.iniciarSesion()
                  │  (valida contra la BD, genera un token de sesión)
                  │
        ┌─────────┴─────────┐
        │                   │
   rol = CAJERO        rol = ADMIN / GERENTE
        │                   │
   POSView               MainShell
   (caja, ventana         (shell única con menú lateral:
    dedicada)               Dashboard + 5 módulos)
```

- **`galax.Main`** es el único punto de entrada. Antes de mostrar cualquier
  ventana, comprueba la conexión a PostgreSQL — si Docker no está levantado,
  el usuario ve un mensaje claro en vez de un error críptico al primer clic.
- **`LoginView`** autentica contra la base de datos (ya no contra archivos de
  texto, como en el TPS original) y **rutea según el rol**: el Cajero va
  directo a la pantalla de caja; Administrador y Gerente comparten una única
  ventana (`MainShell`).
- Toda operación sensible viaja con un **token de sesión** (`GestorSesion`,
  UUID con expiración de 10 minutos de inactividad) que las pantallas y
  controladores validan antes de ejecutar cualquier acción — es la
  "tokenización" mencionada en las reglas del proyecto.

### 2.1 El Cajero: `POSView`

Ventana dedicada, pensada para velocidad en caja, sin menú de módulos. Desde
ahí el cajero:
- Escanea/busca productos y cobra (aplica FEFO automáticamente en perecibles,
  promociones vigentes y canje de puntos).
- Abre, desde botones auxiliares, tres ventanas de apoyo: **Cierre de caja**
  (`CierreCajaView`), **Devoluciones** (`DevolucionesView`) y **Reimpresión de
  ticket** (`ReimpresionView`).
- Tras cobrar, el sistema puede emitir la boleta electrónica automáticamente
  (ver §5).

### 2.2 Administrador / Gerente: `MainShell`

Una sola ventana con **navegación de 3 niveles** (mismo menú para ambos roles;
lo que cambia es qué pueden *hacer* dentro de cada módulo, no qué *ven*):

1. **Dashboard general** (`DashboardGeneralPanel`) — el primer nivel al
   entrar. Para el Administrador es una vista operativa (pendientes del día,
   accesos rápidos); para el Gerente es una "torre de control" (KPIs del mes,
   la ruta del negocio Compras→Inventario→Ventas→Finanzas→RR.HH. y tendencia
   de ventas con gráfico). Se reconstruye con datos frescos cada vez que se
   entra.
2. **Dashboard de módulo** — la pestaña "Resumen" de cada módulo (KPIs +
   gráfico XChart de ese módulo). Se llega ahí directamente al entrar a un
   módulo, o haciendo clic en cualquier tarjeta del dashboard general.
3. **Pantallas operativas** — el resto de pestañas del módulo: listas,
   formularios, diálogos de edición.

El menú lateral (`galax.erp.vista.MainShell`) tiene 6 entradas: Dashboard,
Ventas/CRM, Inventario, Compras, Finanzas y RR.HH. Cada módulo es una vista
(`XxxModuloView`) que vive dentro de un `CardLayout`, con sus propias pestañas
internas (`PestanasModulo`) y un breadcrumb — **no se abren ventanas nuevas al
navegar**, todo ocurre dentro de la misma shell.

---

## 3. Los 5 módulos y sus pestañas

Cada módulo sigue el mismo patrón: una vista `XxxModuloView` con una barra de
pestañas propia. La primera pestaña siempre es "Resumen" (el dashboard del
módulo).

### Ventas / CRM — `VentasModuloView`

| Pestaña | Qué hace |
|---|---|
| Resumen | KPIs y gráfico de ventas del período (dashboard del módulo). |
| Ventas | Listado de ventas registradas, con exportación a PDF/Excel. |
| Clientes | Ficha CRM del cliente (compras, puntos, segmento). |
| Promociones | El Administrador crea promociones (descuento por categoría, por volumen, combos "lleva N paga M") con vigencia por fechas; se aplican solas durante el cobro. |
| Fidelización | Configura la tasa de acumulación de puntos y la equivalencia de canje (soles por punto). |
| Metas | El Gerente define metas de venta por período y ve el avance real contra lo proyectado. |

El propio cobro (POS) no es una pestaña de este módulo: es la ventana
dedicada del Cajero descrita en §2.1.

### Inventario / Almacén — `InventarioModuloView`

| Pestaña | Qué hace |
|---|---|
| Resumen | KPIs de stock, valor de inventario, alertas. |
| Catálogo | Alta/edición de productos, precios, categorías. |
| Lotes | Control de lotes y vencimientos: lotes próximos a vencer (≤30 días) y vencidos, con búsqueda y filtro por estado. |
| Valorización | Costo promedio ponderado del inventario, con fecha de corte histórica. |
| Bajas | Registro de mermas, productos vencidos o dañados, con motivo y responsable; descuenta stock y valoriza la pérdida. |
| Reposición | Sugiere cantidades a reponer según el consumo histórico; puede generar directamente una orden de compra precargada, agrupada por proveedor preferido. |

### Compras / Aprovisionamiento — `ComprasModuloView`

| Pestaña | Qué hace |
|---|---|
| Resumen | Dashboard del módulo (compras del período, órdenes pendientes). |
| Proveedores | Maestro de proveedores (RUC validado, condiciones de pago, no se eliminan si tienen historial: se inactivan). |
| Órdenes de compra | Crea y edita órdenes de compra; si superan el umbral configurado, quedan "pendientes de aprobación" y la bandeja de aprobación del **Gerente** vive integrada aquí mismo (no en un menú aparte). |
| Recepción | Registra la mercadería recibida contra una orden (recepciones parciales incluidas); actualiza stock, lotes/vencimientos y recalcula el costo promedio. |
| Cuentas por pagar | Seguimiento de las obligaciones generadas por compras a crédito (pendiente/parcial/pagada). |

### Finanzas / Contabilidad — `FinanzasModuloView`

| Pestaña | Qué hace |
|---|---|
| Resumen | Dashboard financiero del período. |
| Estado de resultados | Margen bruto por producto/categoría/período (ventas − costo de mercadería vendida) más gastos operativos. |
| Gastos | Registro de gastos operativos clasificados por categoría, fecha y medio de pago. |
| Flujo de caja | Ingresos (ventas) y egresos (compras, gastos) consolidados, distinguiendo efectivo de transferencia. |
| Presupuesto | El Gerente define presupuesto por categoría/período y el sistema alerta desviaciones. |
| Libros | Libro de ventas y de compras, con base imponible e IGV derivados. |
| Fiscal | IGV débito/crédito, renta estimada y un balance simplificado con ROI/ROE. |

Libros y Fiscal son reportes derivados de los datos ya registrados (no captura
manual): se agregaron como valor extra sobre los 4 RF originales del módulo.

### Recursos Humanos — `RrhhModuloView`

| Pestaña | Qué hace |
|---|---|
| Resumen | Dashboard de RR.HH. (dotación, asistencia del día, etc.). |
| Empleados | Maestro de empleados (datos personales, cargo, remuneración), separado de la cuenta de acceso pero vinculable a ella. Permite autocompletar datos por DNI (ver §6). |
| Asistencia | Marcas de entrada/salida; los cajeros las registran automáticamente al abrir/cerrar su turno de caja, el resto del personal las registra el Administrador. Calcula horas trabajadas. |
| Planilla | Calcula la remuneración del período a partir del sueldo base y la asistencia, con descuentos/adicionales y neto a pagar; exportable. |
| Evaluación | Evaluación de desempeño por criterios (1 a 5), con un criterio adicional exclusivo para cajeros ("exactitud en caja"); el Gerente revisa y aprueba. |
| Usuarios | Solo visible para el Administrador: gestión de cuentas de acceso al sistema. |

---

## 4. Arquitectura de capas (MVC)

El proyecto sigue **MVC estricto**: la lógica de negocio nunca vive en la
vista. Todo el código nuevo del ERP vive en el paquete `galax.erp.*`; de
`galax.*` (el TPS original) solo sobrevive lo compartido: el punto de entrada
(`galax.Main`) y utilidades transversales (`galax.util` — tema visual,
íconos, hash de contraseñas, validaciones).

```
galax.erp
├── dominio          Modelo: 35 clases (POJOs), una por tabla — Producto, Venta,
│                     OrdenCompra, Empleado, etc. Montos en BigDecimal (nunca
│                     double) y validaciones en los setters.
├── persistencia      Modelo: acceso a datos.
│   ├── BaseDAO           envoltorio transaccional ACID (enTransaccion) + helpers
│   ├── ConnectionManager conexión a PostgreSQL
│   └── dao/              34 DAO, uno por entidad (patrón DAO puro sobre JDBC)
├── controlador       Controlador: ~18 clases que orquestan DAO ↔ vista y aplican
│                     las reglas de negocio (AuthController, VentaController,
│                     ComprasController, FinanzasController, RrhhController...)
├── vista             Vista: Java Swing. Las XxxModuloView (una por módulo),
│   └── componentes/  sus paneles/pestañas y diálogos, más componentes
│                     reutilizables (KpiCard, PestanasModulo, gráficos).
├── seguridad         GestorSesion — tokens de sesión con expiración.
├── integracion       Clientes HTTP hacia servicios externos (ver §6).
└── util              ExportadorErp — generación de documentos (ver §5).
```

**Persistencia y transacciones.** Cada DAO recibe una `Connection` ya abierta
en vez de manejar su propia conexión, lo que permite **componer** varias
operaciones dentro de una sola transacción ACID vía
`BaseDAO.enTransaccion(...)`: abre la conexión con `autoCommit=false`, ejecuta
el trabajo, hace `commit` si todo va bien y `rollback` completo ante cualquier
excepción. Esto es obligatorio en operaciones que tocan varias tablas a la
vez — el cobro en el POS (venta + detalle + stock + puntos + lote) o la
recepción de una compra (recepción + stock + lote + costo promedio + orden de
compra) — para que nunca quede un cambio a medias en la base de datos.

La base de datos es **PostgreSQL 15.3** (corre en Docker, puerto 5433; 34
tablas + 1 vista), diseñada con convenciones consistentes: nombres en español,
`SERIAL` como clave, `DECIMAL` para montos, borrado lógico (estado
INACTIVO en vez de `DELETE`) y la categoría de producto como tabla propia.

---

## 5. Dónde vive la generación de documentos

Toda la generación de reportes (PDF y Excel) pasa por **una sola clase**:
[`galax.erp.util.ExportadorErp`](../galax-tps/src/galax/erp/util/ExportadorErp.java).

La idea de diseño: cada pantalla arma un objeto genérico `Doc` (título,
metadatos, secciones con pares clave-valor y tablas) y le pide a
`ExportadorErp` que lo vuelque al formato elegido. Así, **cambiar el estilo
visual de todos los reportes del sistema es tocar un solo archivo**, en vez de
repetir lógica de armado de PDF en cada pantalla.

- **PDF** — con la librería **OpenPDF** (`com.lowagie.text.*`): banda de marca
  burdeos, tablas con cabecera sombreada, filas zebra, bordes y montos
  alineados a la derecha.
- **Excel (.xlsx)** — con **Apache POI** (`XSSFWorkbook`): mismos estilos
  visuales, pero los montos quedan como número real (para que Excel pueda
  sumarlos), con cabecera congelada y columnas autoajustadas.
- **CSV** — separador `;` con BOM UTF-8, pensado para intercambio de datos,
  no para presentación.

El método `ExportadorErp.exportarDesde(...)` es el que las pantallas llaman
directamente. Se dispara desde botones "Exportar" en:

- Ventas → pestaña **Ventas** (listado de ventas).
- Finanzas → pestañas **Resumen** (cierre mensual), **Estado de resultados**,
  **Gastos**, **Flujo de caja**, **Presupuesto**, **Libros** y **Fiscal**.
- RR.HH. → pestaña **Planilla**.
- Compras → detalle de una orden de compra (ticket/PDF de la OC).

---

## 6. Dónde vive la integración con APIs externas

El paquete `galax.erp.integracion` concentra **todas** las llamadas HTTP
salientes del sistema (con `java.net.http.HttpClient`, sin librerías de
terceros). Es importante notar el diseño: **las vistas nunca llaman a estas
clases directamente** — siempre pasan por un controlador, que lee la
configuración desde la base de datos, hace la llamada de red **fuera** de
cualquier transacción SQL (para no retener conexiones a la BD mientras se
espera al proveedor externo) y usa un `SwingWorker` para no congelar la
interfaz mientras la respuesta llega.

```
Vista (SwingWorker)  →  Controlador  →  Servicio de integración  →  API externa
```

### 6.1 Consulta de identidad (DNI/RUC)

- **`ServicioIdentidad`** — consulta el DNI o RUC contra una API de terceros
  (APIs Perú, `dniruc.apisperu.com`) y devuelve nombre/razón social para
  autocompletar formularios.
- Orquestado por **`ConsultaIdentidadController`**.
- Se usa en tres pantallas: el POS (autocompletar datos del cliente por DNI al
  cobrar), la pestaña **Empleados** de RR.HH. (autocompletar por DNI) y el
  editor de proveedores en Compras (autocompletar razón social por RUC).
- Si no hay token configurado, la función se apaga sola (el campo queda
  editable a mano) — el sistema nunca depende de que la API esté disponible.

### 6.2 Facturación electrónica

- **`ServicioFacturacion`** — arma el JSON del comprobante y lo envía a
  **Nubefact**, el proveedor de facturación electrónica que interactúa con
  SUNAT.
- Orquestado por **`FacturacionController.emitirBoleta(...)`**, invocado
  automáticamente desde `POSView` justo después de cobrar una venta.
- El diseño evita que un problema de red afecte la caja: la emisión ocurre en
  tres pasos separados — (1) una transacción corta reserva el número de
  boleta y la deja "pendiente"; (2) la llamada HTTP ocurre **fuera** de la
  transacción; (3) otra transacción corta graba el resultado. Si Nubefact
  falla, el comprobante queda "rechazado" para reintentar después, pero **la
  venta ya cobrada nunca se revierte** por eso.
- Tiene dos modos, controlados por el parámetro `facturacion_modo` en la
  tabla `parametro`: **SIMULACION** (genera serie-correlativo y un hash local,
  no contacta a SUNAT — el modo actual, para no emitir comprobantes reales
  durante las pruebas) y **REAL** (emite de verdad contra Nubefact).

### 6.3 Configuración y credenciales

Ambos servicios leen su configuración (URLs, tokens, modo) de la tabla
`parametro` a través de `ParametroDAO` — nada queda hardcodeado en el código.
Los tokens reales **no se versionan** en Git: viven en `sql/config_local.sql`
(ignorado por Git) y se cargan aparte sobre la base ya poblada. Sin
credenciales configuradas, ambas integraciones degradan solas a modo
manual/simulado en vez de fallar.

---

## 7. Cómo se levanta el sistema

1. **Base de datos:** `docker compose up -d` levanta PostgreSQL 15.3 en el
   puerto 5433. En un clon nuevo del repositorio, el dump `sql/datos.sql` deja
   la base ya poblada con datos de prueba.
2. **Aplicación:** se compila con `javac` directo (sin Maven/Gradle) contra
   los `.jar` de `galax-tps/lib` (FlatLaf, driver de PostgreSQL, XChart,
   Ikonli, OpenPDF, Apache POI) y se ejecuta `galax.Main`, normalmente desde
   VS Code.
3. **Login de prueba:** `admin` / `admin1234` (Administrador) o `cajero01` /
   `cajero01` (Cajero); existe además una cuenta `gerente_test` para probar el
   rol Gerente.

---

## 8. En una frase

Un solo programa Java Swing, en capas MVC estrictas, con una base PostgreSQL
transaccional detrás; el usuario entra por un login que lo dirige según su
rol — el Cajero a la caja, Administrador y Gerente a una shell compartida con
cinco módulos navegables por pestañas — y dos piezas de infraestructura
transversal (`ExportadorErp` para documentos, `galax.erp.integracion` para
APIs externas) le dan al sistema sus salidas hacia PDF/Excel y hacia SUNAT sin
que esa lógica se disperse por las pantallas.
