# AS-IS y Capacidades Reales — TPS Galax
**Auditoría de código realizada el 2026-06-04**
Fuente: lectura directa del código fuente en `galax-tps/src/` y archivos `data/*.txt`.

---

## ENTREGABLE 1 — INVENTARIO DE CAPACIDADES REALES

### 1. Estructura de carpetas / paquetes

```
Galax_TPS/
├── galax-tps/
│   └── src/galax/
│       ├── Main.java                   ← punto de entrada
│       ├── controller/                 ← 7 controladores (lógica de negocio)
│       │   ├── AuthController.java
│       │   ├── VentaController.java
│       │   ├── InventarioController.java
│       │   ├── CajaController.java
│       │   ├── DevolucionController.java
│       │   ├── ReporteController.java
│       │   └── UsuarioController.java
│       ├── model/
│       │   ├── entities/               ← 10 entidades del dominio
│       │   │   ├── Usuario, Producto, Venta, ItemVenta
│       │   │   ├── Ticket, Turno, Cliente
│       │   │   ├── Devolucion, MovimientoStock, HistorialPrecio
│       │   └── dao/                    ← 10 DAOs (acceso a archivos .txt)
│       │       ├── UsuarioDAO, ProductoDAO, VentaDAO, ItemVentaDAO
│       │       ├── TicketDAO, TurnoDAO, ClienteDAO
│       │       ├── DevolucionDAO, MovimientoStockDAO, HistorialPrecioDAO
│       ├── util/                       ← 8 utilidades transversales
│       │   ├── FileManager.java        ← toda la E/S de archivos planos
│       │   ├── TokenManager.java       ← sesiones en RAM
│       │   ├── PasswordHasher.java     ← SHA-256 + sal estática
│       │   ├── Validator.java          ← reglas de validación reutilizables
│       │   ├── BackupManager.java      ← copia de seguridad al cerrar caja
│       │   ├── GalaxTheme.java         ← paleta y componentes visuales
│       │   ├── ExportPDF.java          ← PDF 1.4 nativo sin librerías
│       │   └── ExportExcel.java        ← CSV con BOM UTF-8 para Excel
│       └── view/
│           ├── cajero/                 ← 3 vistas del cajero
│           │   ├── LoginView.java
│           │   ├── POSView.java
│           │   └── PantallaClienteView.java
│           └── admin/                  ← 10 vistas del administrador
│               ├── AdminView.java
│               ├── InventarioView.java, EditarProductoDialog.java
│               ├── IngresoMercaderiaDialog.java, AlertasStockDialog.java
│               ├── UsuariosView.java
│               ├── CierreCajaView.java
│               ├── ReportesView.java
│               ├── DevolucionesView.java
│               └── ReimpresionView.java
└── data/                               ← 10 archivos .txt operativos
    ├── productos.txt, ventas.txt, items_venta.txt
    ├── usuarios.txt, tickets.txt, turnos.txt, clientes.txt
    ├── devoluciones.txt, stock_mov.txt, historial_precios.txt
    └── backups/                        ← 6 snapshots automáticos por cierre
        └── YYYY-MM-DD_HH-mm/…
```

**Patrón MVC en la práctica:** La capa Controller concentra toda la lógica de negocio y devuelve objetos `ResultadoXxx` tipados que la vista interpreta sin tomar decisiones de negocio. Los DAOs no tienen lógica; solo leen/escriben a través de `FileManager`. Las entidades tienen validaciones en setters pero no conocen la persistencia.

---

### 2. Modelos — Entidades y validaciones reales

#### `Usuario` (`model/entities/Usuario.java`)
| Atributo | Tipo | Validación real en setter |
|---|---|---|
| id | int | ≥ 0, lanza `IllegalArgumentException` |
| usuario | String | Alfanumérico + guion bajo, 3-20 chars (`Validator.exigirUsuarioValido`) |
| passwordHash | String | Exactamente 64 chars hex (formato SHA-256) |
| rol | String | Solo "CAJERO" o "ADMINISTRADOR" |
| estado | String | Solo "ACTIVO" o "INACTIVO" |
| fechaCreacion | LocalDateTime | Sin validación |
| adminCreadorId | int | ≥ 0 |

**[IMPLEMENTADO]** Validaciones completas y robustas. Contraseña nunca en texto plano.

#### `Producto` (`model/entities/Producto.java`)
| Atributo | Tipo | Validación real en setter |
|---|---|---|
| id | int | ≥ 0 |
| codigoBarras | String | No vacío, máximo 30 chars |
| nombre | String | No vacío, máximo 80 chars |
| categoria | String | Solo 8 valores: ABARROTES, SNACKS, BEBIDAS, LICORES, LÁCTEOS, HIGIENE, LIMPIEZA, OTROS |
| precioVenta | double | Estrictamente > 0 (`exigirPositivo`) |
| precioCompra | double | ≥ 0 (puede ser 0 para consignación) |
| stock | int | ≥ 0 (`exigirNoNegativo`) |
| stockMinimo | int | ≥ 0 |
| estado | String | Solo "ACTIVO" o "INACTIVO" |

**[IMPLEMENTADO]** Validaciones completas. Método `descontarStock()` lanza `IllegalStateException` si cantidad > stock disponible.

#### `Venta` (`model/entities/Venta.java`)
| Atributo | Tipo | Validación real en setter |
|---|---|---|
| id | int | ≥ 0 |
| fechaHora | LocalDateTime | Sin validación |
| idCajero | int | > 0 |
| idTurno | int | ≥ 0 |
| metodoPago | String | Solo "EFECTIVO", "YAPE", "PLIN" o vacío |
| total | double | ≥ 0 (validado al leer CSV) |
| estado | String | Solo "PENDIENTE", "COBRADA", "ANULADA" |
| idCliente | int | Sin validación (0 = sin cliente) |

**[IMPLEMENTADO]** Método `agregarItem()` consolida líneas duplicadas del mismo producto (sin descuento). Método `cantidadEnTicket()` suma unidades ya en ticket para validar stock real disponible.

#### `ItemVenta` (`model/entities/ItemVenta.java`)
| Atributo | Tipo | Validación real |
|---|---|---|
| cantidad | int | > 0 |
| precioUnitario | double | > 0 |
| descuento | double | 0 - 100 (`exigirPorcentajeValido`) |
| idAdminAutoriza | int | ≥ 0, 0 si no hubo descuento |

**[IMPLEMENTADO]** `getSubtotal()` aplica el descuento porcentual correctamente. Guarda nombre y precio como snapshot inmutable.

#### `Ticket` (`model/entities/Ticket.java`)
Correlativo en formato `GLX-000001`. Guarda totalCobrado, montoPagado y vuelto. Campo `impreso` (boolean) para control de reimpresión.
**[IMPLEMENTADO]**

#### `Turno` (`model/entities/Turno.java`)
Tres estados: ABIERTO, CERRADO, CON_DIFERENCIA. Guarda totales calculados y contados por separado. La diferencia = efectivoContado − netoEfectivo (bruto − reembolsos).
**[IMPLEMENTADO]**

#### `Devolucion` (`model/entities/Devolucion.java`)
Dos tipos: REEMBOLSO (devuelve dinero, no modifica stock) y CAMBIO (entrega unidades nuevas, descuenta stock). Inmutable: no tiene métodos de actualización.
**[IMPLEMENTADO]**

#### `MovimientoStock` (`model/entities/MovimientoStock.java`)
Tipos: AJUSTE_MANUAL, INGRESO, VENTA, DEVOLUCION. Guarda stockAnterior y stockNuevo. Inmutable.
**[IMPLEMENTADO]**

#### `HistorialPrecio` (`model/entities/HistorialPrecio.java`)
Registra cambios de precio de venta y compra por separado. Inmutable.
**[IMPLEMENTADO]**

#### `Cliente` (`model/entities/Cliente.java`)
| Atributo | Validación real |
|---|---|
| dni | **Sin validación** — el setter no verifica que sea de 8 dígitos numéricos |
| nombresApellidos | **Sin validación** — el setter no verifica vacío ni longitud |
| fechaRegistro | Sin validación |

**[PARCIAL]** La validación de DNI (formato `\d{8}`) solo se hace en `POSView.solicitarDatosCliente()`, en la vista, no en la entidad. Si se llama a `Cliente.setDni()` directamente desde otro lado, no se valida.

---

### 3. Persistencia — Archivos .txt

**Mecanismo central:** `FileManager.java`. Separador `|` (pipe). Líneas con `#` se ignoran (encabezados). Escritura append usa `synchronized` a nivel de método estático (protección intra-JVM). Reescritura total usa archivo `.tmp` → rename (pseudo-atómica).

#### Archivos operativos en `data/`

| Archivo | Entidad | Esquema CSV real (pipe-separado) |
|---|---|---|
| `usuarios.txt` | Usuario | `ID\|usuario\|SHA256hash\|rol\|estado\|fechaCreacion\|adminCreadorId` |
| `productos.txt` | Producto | `ID\|codigoBarras\|nombre\|categoria\|precioVenta\|precioCompra\|stock\|stockMinimo\|estado` |
| `ventas.txt` | Venta | `ID\|fechaHora\|idCajero\|idTurno\|metodoPago\|total\|estado[|idCliente]` — campo idCliente añadido después; ventas históricas sin él se leen como 0 |
| `items_venta.txt` | ItemVenta | `ID\|idVenta\|idProducto\|nombreProducto\|cantidad\|precioUnitario\|descuento\|idAdminAutoriza` |
| `tickets.txt` | Ticket | `ID\|correlativo\|idVenta\|fechaHora\|totalCobrado\|montoPagado\|vuelto\|impreso` |
| `turnos.txt` | Turno | `ID\|fechaApertura\|fechaCierre\|idAdminApertura\|idAdminCierre\|totEfectCalc\|totDigitCalc\|totEfectContado\|diferencia\|numVentas\|estado\|observaciones` |
| `clientes.txt` | Cliente | `ID\|DNI\|nombresApellidos\|fechaRegistro` |
| `devoluciones.txt` | Devolucion | `ID\|idVentaOriginal\|correlativoTicket\|idProducto\|nombreProducto\|cantidad\|montoDevolver\|tipoResolucion\|motivo\|idAdmin\|nombreAdmin\|fechaHora` |
| `stock_mov.txt` | MovimientoStock | `ID\|idProducto\|nombreProducto\|tipo\|stockAnterior\|stockNuevo\|precioCompraUnit\|idUsuario\|nombreUsuario\|fechaHora\|referencia` |
| `historial_precios.txt` | HistorialPrecio | `ID\|idProducto\|nombreProducto\|pvAnterior\|pvNuevo\|pcAnterior\|pcNuevo\|idAdmin\|nombreAdmin\|fechaHora` |

**Datos reales observados en archivos de producción:**
- 5 usuarios activos (1 admin seed + 2 admins adicionales + 2 cajeros)
- 11 productos activos (incluyendo 1 con stock = 0: Agua San Luis)
- Ventas registradas desde 2026-05-19 hasta 2026-05-29
- 6 cierres de caja; 3 con diferencia (CON_DIFERENCIA)
- **Anomalía detectada:** venta ID 4 tiene total `14.100000000000001` — error de precisión de punto flotante al sumar precios con `double`

**Concurrencia:** `FileManager.agregarLinea()` y `FileManager.reescribirArchivo()` son `synchronized` sobre la clase. Protege solo dentro de un único proceso JVM. Si se ejecutan dos instancias del programa en paralelo (dos PCs en red compartiendo los mismos archivos), la protección no opera.

**No existe archivo `sesiones.txt`** — el Javadoc de `TokenManager` menciona persistencia de sesiones en ese archivo, pero la implementación real guarda las sesiones únicamente en un `HashMap` en memoria. Al reiniciar el proceso, todos los tokens se invalidan.

---

### 4. Seguridad — Token, autenticación y permisos

#### Generación y validación del token
- **Algoritmo:** `UUID.randomUUID().toString()` — UUID v4, 36 caracteres, globalmente único en la práctica.
- **Almacenamiento:** `HashMap<String, SesionActiva>` en memoria estática de `TokenManager`.
- **Expiración:** 10 minutos de inactividad (`MINUTOS_INACTIVIDAD = 10`). Cada llamada a `TokenManager.esValido()` refresca el contador.
- **Invalidación:** logout explícito elimina la entrada del mapa.
- **Hash de contraseña:** SHA-256 con sal estática `"GALAX_TPS_2026_"`. **Sal única para todo el sistema** (no por usuario), que mitiga tablas rainbow pero no protege ante ataques dirigidos si se obtiene el archivo `usuarios.txt`.

#### Qué operaciones validan el token
| Operación | Validación | Fuente |
|---|---|---|
| Escanear producto | `TokenManager.esValido(token)` | `VentaController.escanearProducto()` |
| Cobrar (efectivo/digital) | `TokenManager.esValido(token)` | `VentaController.cobrarEfectivo/Digital()` |
| Aplicar descuento | `TokenManager.esValido(token)` | `VentaController.aplicarDescuento()` |
| Eliminar ítem del ticket | `TokenManager.esValido(token)` | `VentaController.eliminarProductos()` |
| Actualizar stock | `TokenManager.tieneRol(token, ADMINISTRADOR)` | `InventarioController.actualizarStock()` |
| Ingresar mercadería | `TokenManager.tieneRol(token, ADMINISTRADOR)` | `InventarioController.registrarIngreso()` |
| Cerrar caja | `TokenManager.tieneRol(token, ADMINISTRADOR)` | `CajaController.cerrarCaja()` |
| Procesar devolución | `TokenManager.tieneRol(token, ADMINISTRADOR)` | `DevolucionController.procesarDevolucion()` |
| Crear/editar usuario | `TokenManager.tieneRol(token, ADMINISTRADOR)` | `UsuarioController.crear/cambiarEstado/etc.` |
| Historial de ventas | `TokenManager.tieneRol(token, ADMINISTRADOR)` | `ReporteController.historialVentas()` |
| Ranking de productos | `TokenManager.tieneRol(token, ADMINISTRADOR)` | `ReporteController.productosMasVendidos()` |

**[IMPLEMENTADO]** El separación de roles es consistente y real en todos los controladores.

#### Intentos fallidos de login
**[PARCIAL]** `AuthController.registrarIntentoFallido()` solo ejecuta `System.err.println(...)`. No existe archivo de auditoría, no hay bloqueo por número de intentos.

#### Anulación de ventas cobradas
**[NO IMPLEMENTADO]** La entidad `Venta` tiene el estado `ANULADA` y `VentaDAO` tiene `actualizar()`. Sin embargo, no existe ningún flujo de UI ni método de controller que permita cambiar una venta cobrada a `ANULADA`. El contexto original mencionaba "anulación con aprobación de administrador" — esto no está implementado en el código actual.

---

### 5. Funcionalidades del POS / Ventas — Flujo real

**Flujo completo de una venta (`POSView.java` + `VentaController.java`):**

1. **Inicio de sesión** (`LoginView` → `AuthController.iniciarSesion()`) — hashea contraseña, compara con hash guardado, genera UUID token, redirige a `POSView` (cajero) o `AdminView` (admin).

2. **Apertura de ticket** — `new Venta()` en memoria con idCajero del token. idTurno se asigna al cobrar.

3. **Agregar producto** — dos vías:
   - *Escaneo* (Enter en campo de código): `VentaController.escanearProducto()` busca por código de barras, valida activo, valida precio > 0, valida stock disponible contando lo ya en ticket.
   - *Búsqueda manual* (F4): diálogo modal con filtrado en tiempo real por nombre/categoría, spinner de cantidad, `VentaController.agregarProductoManual()`.
   - Productos del mismo artículo sin descuento se consolidan en una sola línea.

4. **Modificar cantidad** — la columna "Cant." es editable directamente en la tabla. `VentaController.cambiarCantidadItem()` valida stock disponible.

5. **Descuento** (F6) — sin autorización de admin (cambio de concepto respecto al diseño original). Porcentaje 0-100 sobre ítems seleccionados o sobre todo el ticket.

6. **Eliminar ítem / cancelar** (F3) — sin autorización de admin (cambio de concepto). Sin selección = cancela toda la venta.

7. **Datos del cliente** — antes de cobrar se solicita DNI (8 dígitos). Si el DNI existe en `clientes.txt` se autocompletaba el nombre. Si es nuevo, se registra. La validación de formato DNI (`\d{8}`) se hace en la vista.

8. **Cobro** — dos métodos:
   - *Efectivo* (F9): ingreso del monto recibido, valida monto > 0 y monto ≥ total, calcula vuelto.
   - *Digital* (F2): selecciona Yape o Plin, el cajero verifica la transferencia en su celular antes de confirmar.

9. **Finalización atómica** (`VentaController.finalizarCobro()`):
   1. `CajaController.asegurarTurnoActivo()` — obtiene o crea turno abierto.
   2. Persiste `Venta` (estado COBRADA) en `ventas.txt`.
   3. Persiste todos los `ItemVenta` en `items_venta.txt`.
   4. Descuenta stock de cada producto en `productos.txt` (con `ProductoDAO.actualizar()`).
   5. Emite `Ticket` con correlativo `GLX-XXXXXX` en `tickets.txt`.
   6. Registra movimientos de auditoría en `stock_mov.txt`.

10. **Ticket mostrado** en diálogo modal (simulación de impresión). Si el ticket tiene vuelto, el título del diálogo muestra `"VUELTO: S/ X.XX"` en grande.

11. **Pantalla del cliente** (`PantallaClienteView`) — ventana secundaria que se actualiza con el último ítem escaneado y el total parcial. Al finalizar muestra mensaje de agradecimiento.

---

### 6. Gestión de inventario

**[IMPLEMENTADO]**
- **Actualización manual de stock** (`InventarioController.actualizarStock()`): cambia la cantidad a un valor específico (conteo físico). Registra movimiento tipo `AJUSTE_MANUAL`.
- **Ingreso de mercadería** (`InventarioController.registrarIngreso()`): suma unidades al stock, actualiza precio de compra más reciente. Registra movimiento tipo `INGRESO`.
- **Edición de producto completa** (`InventarioController.editarProducto()`): modifica todos los atributos. Si cambió el precio, registra en `historial_precios.txt`. Si cambió el stock, registra movimiento de auditoría.
- **Creación y eliminación de productos** — implementadas con detección de duplicados por nombre y código de barras.

**Alertas de stock mínimo [IMPLEMENTADO]**
- `ProductoDAO.listarConStockBajo()` devuelve productos con `stock <= stockMinimo`.
- `InventarioController.obtenerAlertas()` separa en dos listas: los que sí tienen umbral configurado (> 0) y los que no.
- Vista `AlertasStockDialog` muestra ambas listas.
- **No hay notificación automática al cajero.** El cajero no ve alertas; solo el administrador al abrir el módulo de alertas manualmente.

**[NO IMPLEMENTADO]** No existe módulo de gestión de proveedores. El ingreso de mercadería es una operación manual sin vinculación a órdenes de compra ni a un catálogo de proveedores.

---

### 7. Cierre de caja / Reportes

#### Cierre de caja (`CajaController.java` + `CierreCajaView.java`) **[IMPLEMENTADO]**
- Un único turno puede estar abierto a la vez.
- Si no hay turno al cobrar, `CajaController.asegurarTurnoActivo()` crea uno automáticamente con el idCajero de la venta (no del admin). Esto puede generar turnos cuyo `idAdminApertura` es un cajero, no un administrador.
- El cierre calcula: total efectivo bruto − reembolsos efectivo = **neto efectivo** y compara con el efectivo físico contado.
- Diferencia < 0.005 S/ → estado `CERRADO`; caso contrario → `CON_DIFERENCIA` con nota de observaciones.
- **Backup automático** al cerrar caja: copia todos los `.txt` de `/data` a `/data/backups/YYYY-MM-DD_HH-mm/`.
- En los datos reales se observan 3 de 6 cierres con diferencia (incluyendo uno con nota "El administrador tomó 10 soles prestados").

#### Reportes (`ReporteController.java` + `ReportesView.java`) **[IMPLEMENTADO]**
- **Historial de ventas** por rango de fechas y cajero opcional. Incluye ventas anuladas (se muestran pero no suman al total). Calcula resumen con efectivo, digital, reembolsos y neto.
- **Ranking de productos más vendidos** por rango de fechas. Acumula unidades vendidas e ingresos por producto.
- **Exportación PDF** — generado sin librerías externas. Usa la especificación PDF 1.4, fuente Courier monoespaciada, paginación automática cada 48 líneas. Tildes sustituidas por equivalentes ASCII.
- **Exportación CSV** — con BOM UTF-8 y separador punto y coma para Excel en locales hispanos.

---

### 8. Manejo de errores — try-catch y riesgos

#### Dónde hay protección

| Lugar | Tipo de protección |
|---|---|
| `Main.java` | FlatLaf falla → cae al L&F del sistema |
| `AuthController.iniciarSesion()` | `try-catch` global → devuelve `ERROR_SISTEMA` sin dejar estado inconsistente |
| `VentaController.finalizarCobro()` | Fallos parciales retornan `ERROR_SISTEMA`; pero **no hay rollback real** (ver riesgos abajo) |
| `FileManager.reescribirArchivo()` | Usa archivo `.tmp` + rename; si falla, borra `.tmp` y retorna false |
| `FileManager.leerLineas()` | IOException logada, retorna lista vacía |
| `ProductoDAO/UsuarioDAO.listarTodos()` | Líneas malformadas logadas en stderr e ignoradas individualmente |
| `CajaController.cerrarCaja()` | Si falla la persistencia, el turno queda ABIERTO (comportamiento correcto) |
| `BackupManager.realizarBackup()` | No interrumpe el cierre si falla |
| `POSView` — apertura de `PantallaClienteView` | try-catch → el POS sigue funcionando si la pantalla del cliente falla |
| `LoginView.abrirVistaSegunRol()` | `Throwable` capturado → diálogo de error al usuario |

#### Riesgos reales (sin protección adecuada)

1. **Sin rollback atómico en el cobro.** `VentaController.finalizarCobro()` sigue esta secuencia: ① persiste Venta → ② persiste ItemVenta → ③ descuenta stock → ④ emite Ticket → ⑤ registra movimientos. Si el proceso se interrumpe entre ① y ②, quedará una venta cobrada sin ítems. Si se interrumpe entre ② y ③, el stock no se descuenta aunque la venta esté registrada. No existe mecanismo de compensación ni de detección post-fallo.

2. **Pérdida de archivo en reescritura en Windows.** `reescribirArchivo()` hace `archivo.delete()` seguido de `temporal.renameTo(archivo)`. En Windows, `renameTo()` falla si hay otro proceso con el archivo abierto (p. ej. Excel o el Bloc de notas del admin revisando el CSV). En ese caso el archivo original ya fue borrado y el `.tmp` no se renombró → datos perdidos permanentemente.

3. **Precisión de punto flotante en totales.** Totales de ventas se guardan como `double` directo en CSV (ej. `14.100000000000001` observado en `ventas.txt`). Puede generar diferencias de centavos acumuladas en reportes y cierres de caja.

4. **Campo `motivo` en Devolucion puede corromper el CSV.** Si el admin ingresa un motivo con `|` (pipe), el carácter no se sanitiza porque `Devolucion.aLineaCSV()` serializa directamente sin pasar por `FileManager.construirLinea()`. Esto rompería el parseo en la siguiente lectura.

5. **Intentos fallidos no se persisten.** Si un atacante intenta fuerza bruta con el sistema apagado y encendido entre intentos, no hay registro de los intentos anteriores. No existe lockout.

6. **El campo `idAdminApertura` puede contener un `idCajero`.** Cuando el sistema crea turnos automáticamente al cobrar (sin un admin en sesión), usa el `idCajero` como apertura. El turno queda técnicamente abierto "por el cajero", lo que distorsiona los reportes de auditoría.

---

## ENTREGABLE 2 — MAPA DE PROCESOS ACTUALES (AS-IS)

---

### Área 1 — Ventas / POS

**Proceso actual (basado en `POSView.java`, `VentaController.java`):**

El cajero inicia sesión y accede directamente al POS. Escanea el código de barras o busca el producto por nombre (F4). Puede modificar la cantidad directamente en la tabla, aplicar un descuento porcentual (F6), o eliminar ítems (F3). Antes de cobrar, el sistema solicita el DNI del cliente (8 dígitos): si ya existe en el padrón, se autocompletada; si es nuevo, se registra en ese momento. El cobro es en efectivo (F9) o digital Yape/Plin (F2). Al confirmar el pago, el sistema persiste venta + ítems + descuenta stock + emite ticket correlativo GLX-XXXXXX y muestra el ticket en pantalla (simulación de impresión). El cajero solo puede cerrar sesión si el ticket en curso está vacío.

**Puntos de dolor:**

| # | Punto de dolor | Fuente en el código |
|---|---|---|
| PD-1 | **Sin rollback transaccional.** Si el proceso muere entre la escritura de `ventas.txt` y `items_venta.txt`, queda una venta cobrada sin detalle. No hay mecanismo de detección ni recuperación. | `VentaController.finalizarCobro()` |
| PD-2 | **Descuento sin autorización de administrador.** El diseño original exigía aprobación del admin; en el código el cajero puede descontar libremente cualquier porcentaje (0-100%). Riesgo de abuso o error. | `VentaController.aplicarDescuento()`, comentario "Cambio de concepto" |
| PD-3 | **Eliminación de ítems sin autorización.** Igual que el descuento: el cajero elimina ítems sin validación de autoridad superior. | `VentaController.eliminarProductos()` |
| PD-4 | **Sin anulación de ventas cobradas.** Una vez cobrada, una venta no puede anularse desde ninguna interfaz. El estado `ANULADA` existe en el modelo pero no hay flujo implementado. | `Venta.ESTADO_ANULADA` sin uso funcional |
| PD-5 | **Precisión de punto flotante.** Los totales se acumulan sumando `double`, generando errores de representación (ej. `14.100000000000001` en `ventas.txt`). | `Venta.recalcularTotal()`, datos en `ventas.txt` |
| PD-6 | **Simulación de impresión, no impresión real.** El "ticket" se muestra en un diálogo de texto monoespaciado; no existe integración con ninguna impresora POS (protocolo ESC/POS u otro). | `POSView.mostrarTicket()` |
| PD-7 | **El DNI del cliente se valida solo en la vista.** Si el flujo de alta de cliente se invocara desde otro punto, el formato no estaría garantizado. | `POSView.solicitarDatosCliente()` vs `Cliente.setDni()` sin validación |

---

### Área 2 — Inventario / Almacén

**Proceso actual (basado en `InventarioController.java`, `InventarioView.java`, `IngresoMercaderiaDialog.java`, `AlertasStockDialog.java`):**

El administrador accede al módulo de Inventario, que muestra la tabla completa de productos. Puede editar cualquier atributo de un producto (código, nombre, categoría, precios, stock, stock mínimo) en un diálogo modal. Si el precio cambia, el sistema registra automáticamente en `historial_precios.txt`. Si el stock cambia, registra en `stock_mov.txt` como `AJUSTE_MANUAL`. Para ingresos de mercadería real (compra a proveedor), existe un diálogo separado que registra cantidad y precio de costo, incrementa el stock y registra movimiento tipo `INGRESO`. El módulo de alertas muestra los productos con stock ≤ stockMinimo; el administrador tiene que abrir ese módulo manualmente para verlas.

**Puntos de dolor:**

| # | Punto de dolor | Fuente en el código |
|---|---|---|
| PD-8 | **Sin gestión de proveedores.** No existe entidad `Proveedor` ni módulo de órdenes de compra. El ingreso de mercadería es una entrada manual desconectada de cualquier relación comercial. | Sin `ProveedorDAO`, sin `OrdenCompra` |
| PD-9 | **Sin alertas automáticas al cajero.** El cajero no recibe ninguna notificación cuando el stock de un producto baja del mínimo. Puede seguir vendiéndolo hasta llegar a 0. | `AlertasStockDialog` solo accesible desde `AdminView` |
| PD-10 | **Búsqueda lineal O(N) en archivo.** Cada búsqueda (`buscarPorCodigoBarras`, `buscarPorId`) lee todo `productos.txt` de principio a fin. Con catálogos grandes o miles de ventas simultáneas, el rendimiento degrada. | `ProductoDAO.buscarPorCodigoBarras()` itera `listarTodos()` |
| PD-11 | **Reescritura total del catálogo en cada actualización.** Editar un producto genera una reescritura completa de `productos.txt`. Si hay muchos productos y muchas ventas concurrentes, los bloqueos synchronized serializan todas las operaciones. | `ProductoDAO.actualizar()` → `FileManager.reescribirArchivo()` |
| PD-12 | **Eliminación física de productos.** `ProductoDAO.eliminar()` borra la línea permanentemente. Las ventas históricas mantienen el snapshot del nombre en `items_venta.txt`, pero el producto desaparece del catálogo sin posibilidad de recuperación ni auditoría. | `InventarioController.eliminarProducto()` |
| PD-13 | **Motivo de devolución puede corromper el CSV.** Si el motivo contiene el carácter `|`, la línea en `devoluciones.txt` no podrá parsearse correctamente. | `Devolucion.aLineaCSV()` sin sanitización del campo motivo |

---

### Área 3 — Compras / Aprovisionamiento

**Proceso actual:**

**No existe módulo de compras.** El proceso de aprovisionamiento se reduce a la operación "Ingreso de Mercadería" en el módulo de Inventario, donde el administrador ingresa manualmente la cantidad recibida y el precio de costo unitario. No hay órdenes de compra, no hay historial de proveedor, no hay vinculación con facturas externas más allá del campo de texto libre "referencia" que el admin puede dejar vacío.

**Puntos de dolor:**

| # | Punto de dolor |
|---|---|
| PD-14 | **Sin trazabilidad de proveedores.** No se sabe a qué proveedor se le compró, en qué condiciones, ni se puede calcular el costo real de la mercadería comprada en un período. |
| PD-15 | **Sin órdenes de compra.** No existe alerta de reposición automática, ni flujo de solicitud de compra cuando el stock baja del mínimo. La decisión de comprar depende 100% de que el administrador revise manualmente el módulo de alertas. |
| PD-16 | **Sin comparación de precios de costo histórico.** El ingreso actualiza el `precioCompra` del producto con el último valor ingresado. El historial de precio solo registra cambios manuales (edición del producto), no los precios de cada ingreso de proveedor. |

---

### Área 4 — Finanzas / Caja

**Proceso actual (basado en `CajaController.java`, `CierreCajaView.java`, `ReportesView.java`):**

El sistema mantiene un único turno abierto a la vez. Los turnos se crean automáticamente al realizarse el primer cobro si no hay uno ya abierto. El administrador cierra el turno desde `CierreCajaView`: ve el resumen del día (ventas en efectivo, digital, reembolsos, neto efectivo a esperar en la caja) e ingresa el monto físico contado. El sistema calcula la diferencia y cierra el turno como CERRADO o CON_DIFERENCIA. Al cerrar, se ejecuta un backup automático de todos los archivos de datos. Los reportes permiten ver el historial de ventas por rango de fechas con exportación a PDF y CSV.

**Puntos de dolor:**

| # | Punto de dolor | Fuente en el código |
|---|---|---|
| PD-17 | **Turno puede abrirse "a nombre del cajero".** Si el cajero cobra antes de que el admin abra el turno manualmente, `asegurarTurnoActivo()` lo crea con el `idCajero` como apertura. El turno queda asociado al cajero, no al administrador. | `CajaController.asegurarTurnoActivo(int idAdminApertura)` recibe idCajero |
| PD-18 | **Sin monto de apertura de caja.** El turno no registra cuánto dinero había en la caja al abrirlo (fondo de cambio). Solo registra lo recaudado durante el turno, impidiendo un arqueo correcto si el fondo inicial varía. | `Turno` sin campo `montoApertura` en el código real (el encabezado de `turnos.txt` lo menciona, pero el esquema real no lo tiene) |
| PD-19 | **Sin separación de cierres por cajero.** Todos los cajeros comparten el mismo turno. No es posible cerrar el turno de un cajero y dejar abierto el de otro. | `TurnoDAO.obtenerAbierto()` devuelve el único turno abierto global |
| PD-20 | **Encabezado de `turnos.txt` desactualizado.** El bloque de comentarios del archivo describe un esquema simple de 8 campos ("Fecha, ID_Cajero, HoraApertura…"), pero el formato real tiene 12 campos completamente distintos. Genera confusión para quien audite el archivo manualmente. | `FileManager.ENCABEZADOS` para "turnos.txt" vs `Turno.aLineaCSV()` |
| PD-21 | **Precisión de coma flotante en diferencias.** La diferencia `efectivoContado − netoEfectivo` se calcula con `double`. El umbral de cuadre es `Math.abs(diferencia) < 0.005`. Puede producir falsos descuadres de ±0.001 S/ por errores de representación. | `CajaController.cerrarCaja()` |
| PD-22 | **Sin reportes financieros estructurados.** No hay estado de resultados, no hay cálculo de margen bruto (precioVenta − precioCompra), no hay comparativa entre períodos. Los reportes disponibles son historial de ventas y ranking de productos. | `ReporteController.java` |

---

### Área 5 — Gestión de Usuarios / RRHH

**Proceso actual (basado en `UsuarioController.java`, `UsuariosView.java`):**

El administrador accede al módulo de Usuarios y puede crear nuevos cajeros o administradores, desactivar cuentas, restablecer contraseñas y cambiar roles. Las protecciones implementadas son: no se puede desactivar ni eliminar al último administrador activo, no se puede auto-desactivar ni auto-eliminar la propia cuenta en sesión, no se puede cambiar el propio rol estando en sesión. El cambio de nombre de usuario o de rol requiere ingresar la contraseña del usuario afectado (autenticación de segundo factor básico).

**Puntos de dolor:**

| # | Punto de dolor | Fuente en el código |
|---|---|---|
| PD-23 | **Sin auditoría de acciones administrativas.** Las altas, bajas y modificaciones de usuarios no se registran en ningún archivo de log. Solo queda en `adminCreadorId` quién creó la cuenta originalmente, pero no hay registro de quién la modificó o desactivó. | `UsuarioController` sin escritura en log de auditoría |
| PD-24 | **Intentos fallidos de login no persistidos.** `AuthController.registrarIntentoFallido()` solo escribe en `System.err`. No existe lockout de cuenta, ni archivo `intentos_fallidos.txt`. | `AuthController.registrarIntentoFallido()` |
| PD-25 | **Sal de contraseña estática y compartida.** SHA-256 con `"GALAX_TPS_2026_"` para todos los usuarios. Si un atacante obtiene el archivo `usuarios.txt` y descubre la sal (está en el código fuente), puede precomputar un diccionario específico para este sistema. | `PasswordHasher.SAL = "GALAX_TPS_2026_"` |
| PD-26 | **Sin cambio de contraseña por el propio usuario.** El cajero no puede cambiar su propia contraseña desde la UI. Solo un administrador puede restablecerla. Genera dependencia operativa y riesgo si el cajero sospecha que su contraseña fue comprometida. | `UsuarioController` sin `cambiarPasswordPropio()` |
| PD-27 | **Sin control de horario de acceso.** No existe restricción de acceso por horario (ej. el cajero no debería poder ingresar a las 3am). El sistema está disponible 24/7 sin restricciones. | Sin lógica horaria en `AuthController` |

---

## RESUMEN EJECUTIVO DE DISCREPANCIAS CRÍTICAS

| # | Discrepancia | Impacto |
|---|---|---|
| D-1 | **HU-04 y HU-08 cambiaron de concepto sin documentar formalmente.** El diseño exigía autorización del administrador para descuentos y anulación de ítems; la implementación eliminó esa restricción. El código lo menciona como "cambio de concepto" en comentarios, pero no está en la especificación. | Riesgo de fraude interno. |
| D-2 | **Anulación de ventas cobradas no implementada.** El estado `ANULADA` existe en el modelo pero no hay flujo de UI ni de controller para ejercerlo. | Incapacidad de corregir errores de cobro. |
| D-3 | **TokenManager no persiste sesiones en archivo.** El Javadoc dice "se persisten en sesiones.txt" pero eso nunca ocurre. Al reiniciar el sistema, todas las sesiones se invalidan sin aviso. | Inconsistencia entre documentación y comportamiento real. |
| D-4 | **El encabezado de `turnos.txt` describe un esquema completamente diferente** al que el código realmente escribe. Quien intente interpretar ese archivo manualmente será inducido a error. | Corrupción de la auditoría manual. |
| D-5 | **Sin gestión de proveedores.** El diseño implicaba trazabilidad de aprovisionamiento; el código solo ofrece un ajuste manual de stock con precio de costo libre. | Imposibilidad de gestión de compras o cuentas por pagar. |
| D-6 | **Sin rollback real en el cobro.** La "atomicidad" prometida en el comentario de `finalizarCobro()` no existe: cualquier interrupción entre los 5 pasos de persistencia deja datos inconsistentes sin mecanismo de recuperación. | Riesgo de integridad de datos ante fallos de hardware o JVM. |
| D-7 | **Precisión de punto flotante no manejada.** Los totales de ventas se almacenan como `double` sin redondeo, generando valores como `14.100000000000001` en los archivos de producción. | Errores de cuadre y reportes con centavos fantasma. |
| D-8 | **El sistema POS no integra impresora.** El ticket es una simulación en pantalla. Para una operación real de minimarket se requiere integración con impresora POS (ESC/POS o similar). | Inaplicabilidad operativa sin esta integración. |
