**UNIVERSIDAD PRIVADA ANTENOR ORREGO**

**FACULTAD DE INGENIERÍA**

**ESCUELA PROFESIONAL DE INGENIERÍA DE SISTEMAS E INTELIGENCIA ARTIFICIAL**![Carreras para Adultos a Distancia UPAO | CPAD UPAO](data:image/png;base64...)

**PROYECTO DE LABORATORIO**

**SISTEMAS EMPRESARIALES**

Informe de Análisis: Migración del TPS a ERP — Minimarket Galax

**Docente: Santa Cruz Damián Elías Enrique**

**Integrantes:**

Alipio De La Cruz, Ghinna Denisse

Chuquiviguel Castillo, Darieé

Romero Herrera, Jhoselin

Rufino La Rosa, Leonardo

Vásquez Cabada, Bryan

**Ciclo: IV**

**2026-10**

**ÍNDICE**

[1. Resumen Ejecutivo 3](#_gohyxfr3xilm)

[Objetivo 3](#_p44fitqfp2w4)

[Impacto esperado 3](#_x01vf54hqys)

[2. Alcance del Proyecto 3](#_ibs0u2vyv9b6)

[Módulos incluidos 3](#_7wn6je2e65xa)

[Módulos excluidos 4](#_73mrspxvtapa)

[3. Mapa de Procesos Actuales (As-Is) 4](#_xpq7q4zdddmh)

[Área 1 — Ventas / Punto de Venta (POS) 4](#_3dh9rtxxd7sz)

[Área 2 — Inventario / Almacén 6](#_8ukpyq94f63q)

[Área 3 — Compras / Aprovisionamiento 7](#_dkq9fm9tui0)

[Área 4 — Finanzas / Caja 7](#_xssqb5kdus6z)

[Área 5 — Gestión de Usuarios / Recursos Humanos 8](#_co0tfnqyfbt6)

[Hallazgos transversales de plataforma 8](#_6gu5ix33u2s0)

[4. Requerimientos Funcionales y Técnicos 9](#_sc2jffd3hna1)

[Módulo: Ventas / CRM 9](#_9fcku6ce6wqj)

[Módulo: Inventario / Almacén 11](#_bzzo3ch72dlk)

[Módulo: Compras / Aprovisionamiento 13](#_rlswfq19j06l)

[Módulo: Finanzas / Contabilidad 14](#_mmggl3zdb01s)

[Módulo: Recursos Humanos 16](#_mer7s6rjuw42)

[5. Requerimientos No Funcionales 18](#_5ppoqx7jk2n5)

[Rendimiento 18](#_se80wt9ea0mf)

[Seguridad 18](#_9fgxbh1ob9bo)

[Integridad y fiabilidad 19](#_b7v3bs5ufomx)

[Disponibilidad y recuperación 19](#_snom66qwl4l6)

[Concurrencia 19](#_jlh98hnc85gc)

[Usabilidad 19](https://docs.google.com/document/d/1amphsBniesDaxfgqKfxcBi8HRz9zFI8na0-3P8xD7ts/edit#heading=h.mbfjp75zdkao)

[Integración 20](#_fsru6q6si435)

[6. Suposiciones y Restricciones 20](#_qkwysygib741)

[Restricciones 20](#_j7qxta1drh3p)

[Suposiciones 20](#_icq1fqf0wj46)

[7. Riesgos y Mitigaciones 20](#_ixqz3tmw82cx)

**1. Resumen Ejecutivo**

## **Objetivo**

El presente informe sustenta la migración del Sistema de Procesamiento de Transacciones (TPS) del minimarket Galax hacia un sistema de Planificación de Recursos Empresariales (ERP). El TPS actual cumple su propósito operativo en el punto de venta, pero opera sobre archivos planos y resuelve únicamente la transacción de caja. El objetivo de esta fase es centralizar la información del negocio en una base de datos relacional e integrar, en un solo sistema, los procesos de Ventas/CRM, Inventario, Compras, Finanzas y Recursos Humanos, de modo que cada operación alimente de forma consistente a las demás.

## **Impacto esperado**

La migración busca convertir las limitaciones técnicas detectadas en la auditoría del TPS en capacidades de gestión. Los beneficios clave esperados son:

* Integridad transaccional: las operaciones críticas se ejecutarán como transacciones atómicas (ACID), eliminando el riesgo de datos inconsistentes ante fallos de energía o del sistema.
* Exactitud financiera: el uso de tipos de dato exactos para los importes elimina los errores de redondeo de punto flotante observados hoy en producción.
* Visibilidad de gestión: incorporación de control de proveedores y compras, márgenes y estado de resultados, y trazabilidad de inventario por lote y vencimiento, hoy inexistentes.
* Unificación de datos: una única fuente de información para todas las áreas, reemplazando los diez archivos de texto independientes y la búsqueda lineal por consultas indexadas.
* Soporte a la toma de decisiones: reportes financieros y operativos estructurados que el TPS no puede ofrecer.

# **2. Alcance del Proyecto**

## **Módulos incluidos**

Se incorporan los cinco módulos evaluados del ERP. Cada uno extiende o complementa lo que el TPS hace hoy:

**Ventas / CRM:** El TPS ya procesa ventas en caja; el ERP extiende el ciclo comercial hacia la gestión de clientes con historial, fidelización por puntos, un motor de promociones configurable y la postventa (devoluciones y cambios con trazabilidad), capacidades comerciales hoy ausentes.

**Inventario / Almacén:** Es el módulo más maduro del TPS. Se extiende con trazabilidad por lote y fecha de vencimiento (FEFO), kardex valorizado, ajuste por conteo físico y punto de reorden, cerrando el control de vencimientos que el negocio ya había identificado como necesario.

**Compras / Aprovisionamiento:** Inexistente en el TPS. Incorpora el maestro de proveedores, las órdenes de compra, la recepción de mercadería vinculada a la orden y las cuentas por pagar, estableciendo el aprovisionamiento formal.

**Finanzas / Contabilidad:** El TPS solo realiza el cierre de caja. El ERP añade el arqueo con fondo de apertura, el estado de resultados con margen bruto, el registro de gastos operativos y el flujo de caja consolidado.

**Recursos Humanos:** Hoy el TPS solo administra credenciales de acceso. El ERP añade el maestro de empleados, el control de asistencia, el cálculo de planilla y la gestión de vacaciones y permisos.

**Dashboard:** se contempla como complemento de visualización con indicadores en tiempo real, pero no forma parte de los módulos evaluados de esta fase.

## **Módulos excluidos**

Para evitar la expansión descontrolada del proyecto, quedan fuera de esta fase los módulos que no corresponden al modelo de negocio de Galax:

**Despacho / Logística de entrega:** Galax opera 100% de forma presencial: el cliente retira su compra en tienda y no existe reparto a domicilio. La logística de entrega no aplica al modelo de negocio.

**Canal online / E-commerce:** El negocio es B2C físico, sin venta por internet en esta fase. Un módulo de comercio electrónico sería una capacidad sin uso real.

**Fabricación / Producción:** Galax es un comercio minorista que revende productos terminados; no transforma ni produce mercadería, por lo que no requiere un módulo de manufactura.

# **3. Mapa de Procesos Actuales (As-Is)**

Esta sección describe cómo opera hoy el TPS, a partir de la auditoría directa del código fuente. Es importante distinguir entre decisiones de diseño deliberadas y deficiencias técnicas: el equipo aceptó conscientemente ciertas simplificaciones de operación en caja —como permitir que el cajero aplique descuentos o elimine ítems sin autorización del administrador, por practicidad—, por lo que no se consideran puntos de dolor. Solo se listan como puntos de dolor las deficiencias técnicas reales que justifican la migración.

## **Área 1 — Ventas / Punto de Venta (POS)**

**Proceso actual.** El cajero inicia sesión y accede directamente al POS. Escanea el código de barras o busca el producto por nombre, ajusta cantidades, puede aplicar un descuento porcentual y cobrar en efectivo o de forma digital (Yape/Plin). Antes de cobrar se solicita el DNI del cliente: si existe en el padrón se autocompleta, si es nuevo se registra. Al confirmar el pago, el sistema persiste la venta y sus ítems, descuenta el stock, emite un ticket correlativo (GLX-XXXXXX) y lo muestra en pantalla. El cajero solo puede cerrar sesión con el ticket en curso vacío.

![Imagen que contiene Diagrama

Descripción generada automáticamente](data:image/png;base64...)

**Puntos de dolor:**

| **ID** | **Punto de dolor** |
| --- | --- |
| PD-1 | Sin rollback transaccional. El cobro persiste en cinco pasos secuenciales (venta, ítems, stock, ticket, movimientos). Si el proceso se interrumpe entre pasos, quedan datos inconsistentes (venta cobrada sin ítems, o sin descuento de stock), sin mecanismo de detección ni recuperación. |
| PD-2 | Precisión de punto flotante en los montos. Los totales se acumulan como double, generando valores como 14.100000000000001 observado en producción; produce centavos fantasma en reportes y cierres. |
| PD-3 | El comprobante es una simulación en pantalla. El ticket se muestra en un diálogo de texto; no existe integración con impresora POS, lo que limita la operación en una caja real. |
| PD-4 | La validación del DNI del cliente vive solo en la vista. Si el alta de cliente se invocara desde otro punto, el formato no quedaría garantizado: la regla no está en la entidad de dominio. |

## **Área 2 — Inventario / Almacén**

**Proceso actual.** El administrador gestiona el catálogo de productos: crea, edita y elimina artículos y ajusta precios y stock. Los cambios de precio se registran en el historial de precios y los de stock como movimientos (AJUSTE\_MANUAL, INGRESO). El ingreso de mercadería registra cantidad y precio de costo e incrementa el stock. Un módulo de alertas muestra los productos cuyo stock cayó por debajo del mínimo, pero el administrador debe abrirlo manualmente.

**Puntos de dolor:**

| **ID** | **Punto de dolor** |
| --- | --- |
| PD-5 | Las alertas de stock mínimo no llegan al cajero. Solo el administrador las ve, y únicamente si abre el módulo de alertas; el producto puede seguir vendiéndose hasta llegar a cero. |
| PD-6 | Búsqueda lineal O(N) sobre el archivo. Cada búsqueda recorre todo el catálogo de principio a fin; con catálogos grandes o alta concurrencia, el rendimiento se degrada. |
| PD-7 | Reescritura total del catálogo en cada edición. Modificar un producto reescribe el archivo completo; los bloqueos serializan las operaciones y penalizan la concurrencia. |
| PD-8 | Eliminación física de productos. El borrado es permanente; el producto desaparece del catálogo sin posibilidad de recuperación ni auditoría posterior. |
| PD-9 | El campo de texto libre (p. ej. motivo de devolución) puede contener el separador y corromper el archivo, impidiendo su posterior lectura. |

## **Área 3 — Compras / Aprovisionamiento**

**Proceso actual.** No existe un módulo de compras. El aprovisionamiento se reduce a la operación “ingreso de mercadería” dentro de Inventario, donde el administrador ingresa manualmente la cantidad recibida y el precio de costo. No hay órdenes de compra, ni catálogo de proveedores, ni vinculación con documentos externos más allá de un campo de referencia opcional.

**Puntos de dolor:**

| **ID** | **Punto de dolor** |
| --- | --- |
| PD-10 | Sin trazabilidad de proveedores. No se registra a qué proveedor se compró ni en qué condiciones; no se puede calcular el costo real de la mercadería adquirida en un período. |
| PD-11 | Sin órdenes de compra ni reposición automatizada. La decisión de comprar depende por completo de que el administrador revise manualmente las alertas; no hay flujo de solicitud cuando el stock baja del mínimo. |
| PD-12 | Sin historial de precios de costo por ingreso. El ingreso sobrescribe el último precio de compra del producto; no se conserva el costo de cada recepción para comparar proveedores. |

## **Área 4 — Finanzas / Caja**

**Proceso actual.** El sistema mantiene un único turno abierto a la vez, que se crea automáticamente con el primer cobro si no hay uno activo. El administrador cierra el turno comparando el efectivo físico contado contra el neto calculado por el sistema; si la diferencia supera el umbral, el turno queda CON\_DIFERENCIA. Al cerrar se ejecuta un respaldo automático de los archivos. Los reportes permiten ver historial de ventas y ranking de productos, con exportación a PDF y CSV.

**Puntos de dolor:**

| **ID** | **Punto de dolor** |
| --- | --- |
| PD-13 | El turno puede quedar abierto “a nombre del cajero”. Si el cajero cobra antes de que el administrador abra el turno, el sistema lo crea usando el identificador del cajero, distorsionando la auditoría. |
| PD-14 | Sin monto de apertura de caja. El turno no registra el fondo de cambio inicial, lo que impide un arqueo correcto cuando el fondo varía. |
| PD-15 | Sin separación de cierres por cajero. Todos comparten un único turno global; no es posible cerrar el de un cajero y dejar abierto el de otro. |
| PD-16 | Documentación de datos desactualizada. El encabezado del archivo de turnos describe un esquema distinto al que el código realmente escribe, induciendo a error a quien lo audite manualmente. |
| PD-17 | Sin reportes financieros estructurados. No existe estado de resultados, ni cálculo de margen bruto (precio de venta − precio de costo), ni comparativa entre períodos. |

## **Área 5 — Gestión de Usuarios / Recursos Humanos**

**Proceso actual.** El administrador gestiona las cuentas del sistema: crea cajeros o administradores, desactiva cuentas, restablece contraseñas y cambia roles, con protecciones como impedir desactivar al último administrador o auto-modificarse el rol en sesión. La información se limita a las credenciales de acceso; no hay datos laborales del empleado.

**Puntos de dolor:**

| **ID** | **Punto de dolor** |
| --- | --- |
| PD-18 | Sin auditoría de acciones administrativas. Las altas, bajas y modificaciones de cuentas, precios o stock no se registran en una bitácora; no se sabe quién modificó o desactivó una cuenta. |
| PD-19 | Los intentos fallidos de inicio de sesión no se persisten. No hay bloqueo de cuenta tras varios intentos, dejando margen a ataques de fuerza bruta. |
| PD-20 | Sal de contraseña estática y compartida. Se usa una única sal para todos los usuarios y está en el código fuente; si se obtuviera el archivo de usuarios, facilitaría un ataque dirigido. |
| PD-21 | El usuario no puede cambiar su propia contraseña. Solo un administrador puede restablecerla, generando dependencia operativa y riesgo si el cajero sospecha que fue comprometida. |
| PD-22 | Sin control de horario de acceso ni de datos laborales (cargo, contrato, asistencia, planilla): el sistema solo administra credenciales, no personal. |

## **Hallazgos transversales de plataforma**

Además de los puntos por área, la auditoría identificó limitaciones técnicas de la persistencia en archivos planos que afectan a todo el sistema y son, en conjunto, el principal sustento de la migración a base de datos relacional:

* Concurrencia limitada al proceso: la protección de escritura solo opera dentro de una instancia del programa. Si dos terminales en red comparten los mismos archivos, no hay garantía de integridad.
* Riesgo de pérdida de datos en la reescritura: el mecanismo de borrado y renombrado de archivos puede fallar en Windows si otro proceso tiene el archivo abierto, dejando el dato original eliminado y el temporal sin renombrar.
* Sesiones volátiles: los tokens de sesión viven solo en memoria; al reiniciar el sistema se invalidan todos sin aviso, pese a que la documentación del código suponía persistirlos.

# **4. Requerimientos Funcionales y Técnicos**

Se definen 20 requerimientos funcionales (4 por cada módulo evaluado), bajo el formato de la guía: ID, Módulo, Descripción, Prioridad (MoSCoW) y Criterio de Aceptación.

## **Módulo: Ventas / CRM**

**RF-VEN-01**

|  |  |
| --- | --- |
| **ID** | RF-VEN-01 |
| **Módulo** | Ventas / CRM |
| **Descripción** | El sistema debe permitir acumular puntos por las compras asociadas a un cliente registrado, según una regla configurable por el Administrador, y permitir canjearlos como descuento en compras futuras. |
| **Prioridad** | Should (Debería tener) |
| **Criterio de Aceptación** | * El Administrador define la tasa de acumulación (puntos por sol) y la equivalencia de canje; los cambios no afectan retroactivamente los puntos ya acumulados. * Al cobrar una venta asociada a un cliente, sus puntos se actualizan automáticamente y quedan visibles en su ficha. * El cajero puede canjear puntos como descuento; el sistema valida que el cliente tenga saldo suficiente e impide canjear más de lo disponible. |

**RF-VEN-02**

|  |  |
| --- | --- |
| **ID** | RF-VEN-02 |
| **Módulo** | Ventas / CRM |
| **Descripción** | El sistema debe permitir al Administrador definir promociones (descuento por categoría, combos, descuento por volumen) con vigencia por fechas, que se apliquen automáticamente al ticket cuando se cumplan las condiciones. |
| **Prioridad** | Should (Debería tener) |
| **Criterio de Aceptación** | * El Administrador crea promociones con tipo, condición, valor y rango de vigencia; fuera de ese rango no aplican. * Durante la venta, el sistema detecta y aplica automáticamente las promociones vigentes sobre el ticket, sin intervención del cajero. * Las promociones aplicadas quedan registradas en el detalle de la venta para auditoría y reportes. |

**RF-VEN-03**

|  |  |
| --- | --- |
| **ID** | RF-VEN-03 |
| **Módulo** | Ventas / CRM |
| **Descripción** | El sistema debe clasificar automáticamente a los clientes en segmentos según su comportamiento de compra (frecuencia y monto acumulado) —por ejemplo nuevo, recurrente y preferente— para apoyar acciones comerciales diferenciadas. |
| **Prioridad** | Could (Podría tener) |
| **Criterio de Aceptación** | * El Administrador define los criterios de cada segmento (umbrales de frecuencia y/o monto en un período). * El sistema recalcula periódicamente el segmento de cada cliente y lo muestra en su ficha. * Es posible filtrar y listar clientes por segmento para campañas o reportes. |

**RF-VEN-04**

|  |  |
| --- | --- |
| **ID** | RF-VEN-04 |
| **Módulo** | Ventas / CRM |
| **Descripción** | El sistema debe permitir al Gerente definir metas de venta por período (global y, opcionalmente, por categoría o por cajero) y medir automáticamente el avance real frente a la meta. |
| **Prioridad** | Should (Debería tener) |
| **Criterio de Aceptación** | * El Gerente registra una meta con período, alcance (global, por categoría o por cajero) y monto objetivo. * El sistema calcula el avance acumulado a partir de las ventas registradas y lo expresa en monto y porcentaje. * El sistema señala visualmente las metas cumplidas, en riesgo y no cumplidas al cierre del período. |

## **Módulo: Inventario / Almacén**

**RF-INV-01**

|  |  |
| --- | --- |
| **ID** | RF-INV-01 |
| **Módulo** | Inventario / Almacén |
| **Descripción** | El sistema debe registrar, en cada ingreso de mercadería, el lote y la fecha de vencimiento de los productos perecibles, gestionar el stock por lote aplicando salida FEFO (primero en vencer, primero en salir) en las ventas y alertar sobre lotes próximos a vencer o vencidos. |
| **Prioridad** | Must (Debe tener) |
| **Criterio de Aceptación** | * Al ingresar un producto perecible, el sistema obliga a capturar lote y fecha de vencimiento; sin ellos no guarda el ingreso. * Al vender, el descuento de stock toma primero el lote con vencimiento más próximo (FEFO). * El sistema lista los lotes con vencimiento menor o igual a 30 días e impide la venta de lotes ya vencidos. |

**RF-INV-02**

|  |  |
| --- | --- |
| **ID** | RF-INV-02 |
| **Módulo** | Inventario / Almacén |
| **Descripción** | El sistema debe calcular y mantener el costo promedio ponderado de cada producto a partir de las recepciones de compra y valorizar el inventario disponible a ese costo. |
| **Prioridad** | Should (Debería tener) |
| **Criterio de Aceptación** | * Cada recepción de mercadería recalcula el costo promedio ponderado del producto considerando el stock previo y el nuevo ingreso. * El sistema permite consultar el valor total del inventario valorizado a costo promedio en una fecha dada. * El costo promedio se utiliza como costo de la mercadería vendida en el cálculo de margen (RF-FIN-01). |

**RF-INV-03**

|  |  |
| --- | --- |
| **ID** | RF-INV-03 |
| **Módulo** | Inventario / Almacén |
| **Descripción** | El sistema debe permitir registrar bajas de inventario por merma, vencimiento o daño, indicando producto, lote, cantidad, motivo y responsable, afectando el stock y registrando la pérdida valorizada. |
| **Prioridad** | Should (Debería tener) |
| **Criterio de Aceptación** | * El registro de una baja exige producto, cantidad y motivo (vencido, dañado, merma) y queda asociado al usuario y la fecha. * Al confirmar, el stock disminuye y, cuando aplica, descuenta del lote correspondiente. * El sistema reporta las bajas del período valorizadas a costo y agrupadas por motivo. |

**RF-INV-04**

|  |  |
| --- | --- |
| **ID** | RF-INV-04 |
| **Módulo** | Inventario / Almacén |
| **Descripción** | El sistema debe sugerir cantidades de reposición por producto a partir de su rotación histórica (consumo promedio en un período), yendo más allá del umbral fijo de stock mínimo. |
| **Prioridad** | Could (Podría tener) |
| **Criterio de Aceptación** | * El sistema calcula el consumo promedio por producto en un período configurable. * A partir del consumo y el stock actual, sugiere una cantidad de reposición estimada para cubrir un horizonte definido. * La sugerencia puede revisarse y usarse como base para una orden de compra (RF-COM-02). |

## **Módulo: Compras / Aprovisionamiento**

**RF-COM-01**

|  |  |
| --- | --- |
| **ID** | RF-COM-01 |
| **Módulo** | Compras / Aprovisionamiento |
| **Descripción** | El sistema debe permitir registrar y mantener un maestro de proveedores (razón social, RUC, contacto, condiciones de pago) y asociar los productos a sus proveedores habituales. |
| **Prioridad** | Must (Debe tener) |
| **Criterio de Aceptación** | * El sistema permite crear, editar, buscar e inactivar proveedores; el RUC se valida (11 dígitos) y no admite duplicados. * Cada producto puede asociarse a uno o más proveedores, registrando su precio de costo de referencia. * No se permite eliminar un proveedor con órdenes de compra asociadas; en su lugar se inactiva, conservando la trazabilidad. |

**RF-COM-02**

|  |  |
| --- | --- |
| **ID** | RF-COM-02 |
| **Módulo** | Compras / Aprovisionamiento |
| **Descripción** | El sistema debe permitir generar órdenes de compra a un proveedor y exigir la aprobación del Gerente cuando el monto total supere un umbral configurable, antes de poder enviarse. |
| **Prioridad** | Must (Debe tener) |
| **Criterio de Aceptación** | * El sistema permite crear una orden de compra con proveedor, productos, cantidades y costos, calculando el total automáticamente. * Si el total supera el umbral configurado, la orden queda “pendiente de aprobación” y solo el Gerente puede aprobarla; por debajo del umbral, el Administrador puede enviarla. * Ninguna orden sobre el umbral se envía al proveedor sin la aprobación registrada del Gerente (con usuario y fecha). |

**RF-COM-03**

|  |  |
| --- | --- |
| **ID** | RF-COM-03 |
| **Módulo** | Compras / Aprovisionamiento |
| **Descripción** | El sistema debe permitir registrar la recepción de mercadería contra una orden de compra, validando lo recibido frente a lo solicitado y actualizando stock (con lote y vencimiento cuando aplique), costo y el estado de la orden. |
| **Prioridad** | Should (Debería tener) |
| **Criterio de Aceptación** | * La recepción referencia una orden de compra existente y muestra las cantidades pedidas frente a las recibidas, admitiendo recepciones parciales. * Al confirmar, el stock se incrementa (registrando lote y vencimiento si son perecibles) y se recalcula el costo promedio (RF-INV-02). * El estado de la orden se actualiza a recibida total o parcial según lo ingresado. |

**RF-COM-04**

|  |  |
| --- | --- |
| **ID** | RF-COM-04 |
| **Módulo** | Compras / Aprovisionamiento |
| **Descripción** | El sistema debe registrar las obligaciones de pago generadas por las compras a crédito y permitir su seguimiento (pendiente, parcial, pagada), enlazando con el flujo de caja. |
| **Prioridad** | Could (Podría tener) |
| **Criterio de Aceptación** | * Cada recepción con condición de pago a crédito genera una cuenta por pagar con su fecha de vencimiento. * El sistema permite registrar pagos totales o parciales y actualiza el saldo y el estado. * El sistema lista las cuentas por pagar pendientes y próximas a vencer, y el total adeudado por proveedor. |

## **Módulo: Finanzas / Contabilidad**

**RF-FIN-01**

|  |  |
| --- | --- |
| **ID** | RF-FIN-01 |
| **Módulo** | Finanzas / Contabilidad |
| **Descripción** | El sistema debe calcular el margen bruto (ventas − costo de la mercadería vendida, a costo promedio) por producto, categoría y período, y presentar un estado de resultados básico. |
| **Prioridad** | Must (Debe tener) |
| **Criterio de Aceptación** | * El sistema calcula, para un período dado, las ventas netas, el costo de la mercadería vendida y el margen bruto. * El margen se desglosa por producto y por categoría, identificando los de mayor y menor rentabilidad. * El estado de resultados incorpora los gastos operativos (RF-FIN-02) para mostrar el resultado del período. |

**RF-FIN-02**

|  |  |
| --- | --- |
| **ID** | RF-FIN-02 |
| **Módulo** | Finanzas / Contabilidad |
| **Descripción** | El sistema debe permitir registrar los gastos operativos (alquiler, servicios, personal, otros) clasificados por categoría y fecha, para integrarlos al estado de resultados y al flujo de caja. |
| **Prioridad** | Should (Debería tener) |
| **Criterio de Aceptación** | * El sistema permite registrar un gasto con monto, fecha, categoría y descripción; valida que el monto sea positivo. * Los gastos se pueden consultar y totalizar por categoría y por período. * Los gastos alimentan automáticamente el estado de resultados (RF-FIN-01) y el flujo de caja (RF-FIN-03). |

**RF-FIN-03**

|  |  |
| --- | --- |
| **ID** | RF-FIN-03 |
| **Módulo** | Finanzas / Contabilidad |
| **Descripción** | El sistema debe consolidar los ingresos (ventas) y egresos (compras y gastos) en un flujo de caja por período, distinguiendo efectivo y transferencia, para dar visibilidad de la liquidez del negocio. |
| **Prioridad** | Could (Podría tener) |
| **Criterio de Aceptación** | * El sistema presenta, para un rango de fechas, los ingresos por ventas y los egresos por compras y gastos, con el saldo neto. * El flujo de caja distingue los movimientos en efectivo de los realizados por transferencia (Yape/Plin). * La información proviene automáticamente de ventas, recepciones y gastos, sin recaptura manual. |

**RF-FIN-04**

|  |  |
| --- | --- |
| **ID** | RF-FIN-04 |
| **Módulo** | Finanzas / Contabilidad |
| **Descripción** | El sistema debe permitir al Gerente definir un presupuesto por categoría de gasto y período, y comparar automáticamente la ejecución real contra lo presupuestado, alertando las desviaciones. |
| **Prioridad** | Could (Podría tener) |
| **Criterio de Aceptación** | * El Gerente registra los montos presupuestados por categoría y período. * El sistema compara el gasto real acumulado contra el presupuesto y muestra la desviación en monto y porcentaje. * El sistema alerta cuando una categoría supera, o está por superar, su presupuesto. |

## **Módulo: Recursos Humanos**

**RF-RH-01**

|  |  |
| --- | --- |
| **ID** | RF-RH-01 |
| **Módulo** | Recursos Humanos |
| **Descripción** | El sistema debe mantener un maestro de empleados con datos personales, cargo, tipo de contrato y remuneración, separado de la cuenta de usuario de acceso y vinculado a ella. |
| **Prioridad** | Must (Debe tener) |
| **Criterio de Aceptación** | * El sistema permite registrar, editar e inactivar empleados con datos personales, cargo, fecha de ingreso y remuneración base; el DNI se valida y no admite duplicados. * Cada empleado puede vincularse a una cuenta de usuario (cajero, administrador o gerente), manteniendo separados el dato laboral y el de acceso. * No se permite eliminar un empleado con historial; se inactiva, conservando sus registros de asistencia y planilla. |

**RF-RH-02**

|  |  |
| --- | --- |
| **ID** | RF-RH-02 |
| **Módulo** | Recursos Humanos |
| **Descripción** | El sistema debe registrar las entradas y salidas de los empleados para controlar la jornada efectiva y calcular las horas trabajadas, tardanzas y ausencias por período. |
| **Prioridad** | Should (Debería tener) |
| **Criterio de Aceptación** | * El sistema permite registrar marcas de entrada y salida por empleado, con fecha y hora. * El sistema calcula las horas trabajadas por período y señala tardanzas o ausencias respecto al horario esperado. * El control de asistencia es independiente del turno de caja y consultable por el Administrador y el Gerente. |

**RF-RH-03**

|  |  |
| --- | --- |
| **ID** | RF-RH-03 |
| **Módulo** | Recursos Humanos |
| **Descripción** | El sistema debe calcular la planilla del período por empleado a partir de su remuneración y la asistencia registrada, generando el detalle de pago. |
| **Prioridad** | Should (Debería tener) |
| **Criterio de Aceptación** | * El sistema calcula la remuneración del período considerando el sueldo base y la asistencia registrada (RF-RH-02). * El cálculo contempla descuentos y, cuando corresponda, montos adicionales, mostrando el neto a pagar. * La planilla generada queda registrada por período y es consultable y exportable. |

**RF-RH-04**

|  |  |
| --- | --- |
| **ID** | RF-RH-04 |
| **Módulo** | Recursos Humanos |
| **Descripción** | El sistema debe permitir registrar evaluaciones periódicas de desempeño por empleado sobre un conjunto de criterios predefinidos, calificados en una escala de 1 a 5, calculando un puntaje resultante y registrando comentarios, para ser revisadas y aprobadas por el Gerente. Los criterios transversales aplican a todo el personal: (1) Puntualidad y asistencia, (2) Atención al cliente, (3) Trabajo en equipo y actitud, (4) Responsabilidad y cumplimiento de normas, (5) Honestidad e integridad y (6) Manejo de inventario y orden. Adicionalmente, el criterio (7) Exactitud en caja aplica únicamente a los empleados con rol Cajero. |
| **Prioridad** | Could (Podría tener) |
| **Criterio de Aceptación** | * El sistema registra una evaluación por empleado y período calificando cada criterio en una escala de 1 a 5; para los empleados con rol Cajero se incluye el criterio “Exactitud en caja”, y para el resto solo se consideran los seis criterios transversales. * El sistema calcula automáticamente el puntaje resultante de la evaluación como el promedio de los criterios aplicables y permite registrar comentarios. * El Gerente revisa y aprueba la evaluación, que queda asociada al empleado con fecha y responsable; una vez aprobada no puede modificarse. * El sistema muestra el historial de evaluaciones por empleado y permite comparar su puntaje entre períodos. |

# **5. Requerimientos No Funcionales**

## **Rendimiento**

| **ID** | **Requerimiento no funcional** |
| --- | --- |
| RNF-R-01 | Las búsquedas de productos y clientes deben resolverse mediante índices de la base de datos, con respuesta inferior a 1 segundo incluso con catálogos de miles de registros (supera la búsqueda lineal actual). |
| RNF-R-02 | El registro y cobro de una venta debe completarse en menos de 2 segundos desde la confirmación del pago, manteniendo la agilidad en horas pico. |
| RNF-R-03 | La generación de comprobantes y reportes (historial, ranking, estado de resultados) debe completarse en menos de 5 segundos para un rango mensual. |

## **Seguridad**

| **ID** | **Requerimiento no funcional** |
| --- | --- |
| RNF-S-01 | El acceso se controla por roles diferenciados (Cajero, Administrador); cada operación crítica exige un token de sesión válido. |
| RNF-S-02 | Las contraseñas se almacenan con hash y sal única por usuario, nunca en texto plano (supera la sal estática compartida actual). |
| RNF-S-03 | El sistema registra una bitácora de auditoría de las acciones administrativas (gestión de usuarios, cambios de precio, ajustes de inventario) con usuario, fecha y hora. |
| RNF-S-04 | El sistema persiste los intentos fallidos de inicio de sesión y aplica bloqueo temporal de la cuenta tras un número definido de intentos. |
| RNF-S-05 | Las sesiones expiran por inactividad y mantienen su estado de forma consistente, sin invalidarse de manera silenciosa ante un reinicio. |

## **Integridad y fiabilidad**

| **ID** | **Requerimiento no funcional** |
| --- | --- |
| RNF-I-01 | Las operaciones que afectan a varias entidades (cobro de venta, recepción de compra) deben ejecutarse como transacciones atómicas (ACID); ante un fallo, el sistema revierte la operación completa. |
| RNF-I-02 | Los importes monetarios se almacenan y operan con tipo de dato exacto (DECIMAL), eliminando los errores de redondeo de punto flotante. |
| RNF-I-03 | El motor de base de datos garantiza la integridad referencial entre entidades (venta–ítems, compra–recepción, empleado–planilla). |

## **Disponibilidad y recuperación**

| **ID** | **Requerimiento no funcional** |
| --- | --- |
| RNF-D-01 | El sistema realiza copias de seguridad periódicas y permite recuperar un estado consistente ante cortes de energía, sin perder transacciones confirmadas (durabilidad). |
| RNF-D-02 | El sistema opera de forma continua durante el horario de atención (8:00 – 24:00) sin reinicios manuales. |

## **Concurrencia**

| **ID** | **Requerimiento no funcional** |
| --- | --- |
| RNF-C-01 | La base de datos permite el acceso concurrente de varias terminales (caja y administración) sin corrupción de datos, superando la protección intra-proceso actual. |

## **Usabilidad**

| **ID** | **Requerimiento no funcional** |
| --- | --- |
| RNF-U-01 | La interfaz se mantiene en español, orientada a teclado y lector de código de barras en el POS, con baja curva de aprendizaje y mensajes de error claros y accionables. |

## **Integración**

| **ID** | **Requerimiento no funcional** |
| --- | --- |
| RNF-IN-01 | La arquitectura es modular y expone interfaces internas claras entre módulos (Ventas, Inventario, Compras, Finanzas, RRHH), dejando el sistema preparado para integraciones externas futuras sin reescribir el núcleo. |

# **6. Suposiciones y Restricciones**

## **Restricciones**

* Contexto académico: el desarrollo se realiza en el marco del curso, con tiempo y recursos acotados al calendario lectivo.
* Persistencia objetivo: en esta fase la persistencia migra a una base de datos relacional (SQL), reemplazando los archivos planos del TPS.
* Infraestructura local: el sistema opera sobre la red local de la tienda, sin dependencia de internet para las funciones principales de venta.
* Alcance de una sola tienda: la implementación se limita al local actual; no se contempla operación multi-sucursal en esta fase.
* Hardware existente: se reutilizan los equipos actuales de la tienda (terminal de caja y equipo administrativo).

## **Suposiciones**

* El personal recibirá la capacitación necesaria antes del despliegue de cada módulo.
* Los archivos de datos actuales del TPS están disponibles y constituyen la fuente para la carga inicial del ERP.
* Los datos históricos pueden depurarse y estandarizarse antes de su migración.
* La tienda mantiene los medios de pago actuales (efectivo y transferencia Yape/Plin).

**Oportunidad futura (no exigible en esta fase).** Se identifica como posible mejora, fuera del alcance de este informe y sin condicionar ningún requerimiento, la integración vía API con SUNAT (comprobantes electrónicos) y con RENIEC (validación de identidad). Su eventual incorporación se evaluaría en una fase posterior.

# **7. Riesgos y Mitigaciones**

| **Riesgo** | **Impacto** | **Mitigación** |
| --- | --- | --- |
| Errores o pérdidas al migrar los datos de los archivos planos al esquema relacional. | Alto | Migrar primero a un entorno de prueba, verificar totales de control (número de registros y montos) contra los archivos originales y cargar de forma secuencial: datos maestros antes que transaccionales. |
| La conversión de montos de punto flotante a tipo exacto revela descuadres históricos. | Medio | Aplicar redondeo controlado a dos decimales durante la migración y conciliar los totales por turno antes de dar la carga por válida. |
| Resistencia al cambio por parte del personal (cajeros y administrador). | Medio | Capacitación previa al despliegue y operación paralela TPS–ERP durante un periodo prudencial para comparar resultados. |
| Pérdida de datos durante la transición entre sistemas. | Alto | Mantener el TPS y sus respaldos operativos hasta validar el ERP; generar copias de seguridad antes de cada fase de carga. |
| Expansión descontrolada del alcance (scope creep). | Medio | Alcance acotado a cinco módulos, exclusiones definidas explícitamente y priorización MoSCoW. |
| Curva de aprendizaje de módulos nuevos (Compras, Finanzas, RRHH) inexistentes en el TPS. | Medio | Despliegue por módulos comenzando por los de prioridad Must y material de capacitación por rol. |
| Problemas de integridad ante la operación concurrente de varias terminales. | Medio | Uso de transacciones y bloqueos del motor relacional (ACID), validado en el entorno de prueba con carga simulada. |
| Baja calidad de los datos fuente (duplicados, formatos inconsistentes). | Medio | Etapa previa de depuración y mapeo de datos, estandarizando formatos y eliminando duplicados antes de la carga. |