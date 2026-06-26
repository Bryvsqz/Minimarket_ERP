# Requerimientos Funcionales del ERP – Galax

Funciones nuevas que el sistema aún no realiza. Las capacidades ya presentes en el TPS (registro de clientes, devoluciones, alerta simple de stock, cierre de caja, ajuste manual de stock y gestión de usuarios) se dan por adaptadas y extendidas al ERP y no se listan aquí.

**Total:** 20 RF en 5 módulos (4 por módulo). **Prioridades:** 5 Must, 9 Should, 6 Could. **Persistencia objetivo:** PostgreSQL. **Roles:** Cajero, Administrador y Gerente. SUNAT/RENIEC no forman parte de ningún RF.

## Módulo: Ventas / CRM

### RF-VEN-01

- **Módulo:** Ventas / CRM
- **Prioridad:** Should (Debería tener)
- **Descripción:** El sistema debe permitir acumular puntos por las compras asociadas a un cliente registrado, según una regla configurable por el Administrador, y permitir canjearlos como descuento en compras futuras.
- **Criterios de aceptación:**
  - El Administrador define la tasa de acumulación (puntos por sol) y la equivalencia de canje; los cambios no afectan retroactivamente los puntos ya acumulados.
  - Al cobrar una venta asociada a un cliente, sus puntos se actualizan automáticamente y quedan visibles en su ficha.
  - El cajero puede canjear puntos como descuento; el sistema valida que el cliente tenga saldo suficiente e impide canjear más de lo disponible.

### RF-VEN-02

- **Módulo:** Ventas / CRM
- **Prioridad:** Should (Debería tener)
- **Descripción:** El sistema debe permitir al Administrador definir promociones (descuento por categoría, combos, descuento por volumen) con vigencia por fechas, que se apliquen automáticamente al ticket cuando se cumplan las condiciones.
- **Criterios de aceptación:**
  - El Administrador crea promociones con tipo, condición, valor y rango de vigencia; fuera de ese rango no aplican.
  - Durante la venta, el sistema detecta y aplica automáticamente las promociones vigentes sobre el ticket, sin intervención del cajero.
  - Las promociones aplicadas quedan registradas en el detalle de la venta para auditoría y reportes.

### RF-VEN-03

- **Módulo:** Ventas / CRM
- **Prioridad:** Could (Podría tener)
- **Descripción:** El sistema debe clasificar automáticamente a los clientes en segmentos según su comportamiento de compra (frecuencia y monto acumulado) —por ejemplo nuevo, recurrente y preferente— para apoyar acciones comerciales diferenciadas.
- **Criterios de aceptación:**
  - El Administrador define los criterios de cada segmento (umbrales de frecuencia y/o monto en un período).
  - El sistema recalcula periódicamente el segmento de cada cliente y lo muestra en su ficha.
  - Es posible filtrar y listar clientes por segmento para campañas o reportes.

### RF-VEN-04

- **Módulo:** Ventas / CRM
- **Prioridad:** Should (Debería tener)
- **Descripción:** El sistema debe permitir al Gerente definir metas de venta por período (global y, opcionalmente, por categoría o por cajero) y medir automáticamente el avance real frente a la meta.
- **Criterios de aceptación:**
  - El Gerente registra una meta con período, alcance (global, por categoría o por cajero) y monto objetivo.
  - El sistema calcula el avance acumulado a partir de las ventas registradas y lo expresa en monto y porcentaje.
  - El sistema señala visualmente las metas cumplidas, en riesgo y no cumplidas al cierre del período.

## Módulo: Inventario / Almacén

### RF-INV-01

- **Módulo:** Inventario / Almacén
- **Prioridad:** Must (Debe tener)
- **Descripción:** El sistema debe registrar, en cada ingreso de mercadería, el lote y la fecha de vencimiento de los productos perecibles, gestionar el stock por lote aplicando salida FEFO (primero en vencer, primero en salir) en las ventas y alertar sobre lotes próximos a vencer o vencidos.
- **Criterios de aceptación:**
  - Al ingresar un producto perecible, el sistema obliga a capturar lote y fecha de vencimiento; sin ellos no guarda el ingreso.
  - Al vender, el descuento de stock toma primero el lote con vencimiento más próximo (FEFO).
  - El sistema lista los lotes con vencimiento menor o igual a 30 días e impide la venta de lotes ya vencidos.

### RF-INV-02

- **Módulo:** Inventario / Almacén
- **Prioridad:** Should (Debería tener)
- **Descripción:** El sistema debe calcular y mantener el costo promedio ponderado de cada producto a partir de las recepciones de compra y valorizar el inventario disponible a ese costo.
- **Criterios de aceptación:**
  - Cada recepción de mercadería recalcula el costo promedio ponderado del producto considerando el stock previo y el nuevo ingreso.
  - El sistema permite consultar el valor total del inventario valorizado a costo promedio en una fecha dada.
  - El costo promedio se utiliza como costo de la mercadería vendida en el cálculo de margen (RF-FIN-01).

### RF-INV-03

- **Módulo:** Inventario / Almacén
- **Prioridad:** Should (Debería tener)
- **Descripción:** El sistema debe permitir registrar bajas de inventario por merma, vencimiento o daño, indicando producto, lote, cantidad, motivo y responsable, afectando el stock y registrando la pérdida valorizada.
- **Criterios de aceptación:**
  - El registro de una baja exige producto, cantidad y motivo (vencido, dañado, merma) y queda asociado al usuario y la fecha.
  - Al confirmar, el stock disminuye y, cuando aplica, descuenta del lote correspondiente.
  - El sistema reporta las bajas del período valorizadas a costo y agrupadas por motivo.

### RF-INV-04

- **Módulo:** Inventario / Almacén
- **Prioridad:** Could (Podría tener)
- **Descripción:** El sistema debe sugerir cantidades de reposición por producto a partir de su rotación histórica (consumo promedio en un período), yendo más allá del umbral fijo de stock mínimo.
- **Criterios de aceptación:**
  - El sistema calcula el consumo promedio por producto en un período configurable.
  - A partir del consumo y el stock actual, sugiere una cantidad de reposición estimada para cubrir un horizonte definido.
  - La sugerencia puede revisarse y usarse como base para una orden de compra (RF-COM-02).

## Módulo: Compras / Aprovisionamiento

### RF-COM-01

- **Módulo:** Compras / Aprovisionamiento
- **Prioridad:** Must (Debe tener)
- **Descripción:** El sistema debe permitir registrar y mantener un maestro de proveedores (razón social, RUC, contacto, condiciones de pago) y asociar los productos a sus proveedores habituales.
- **Criterios de aceptación:**
  - El sistema permite crear, editar, buscar e inactivar proveedores; el RUC se valida (11 dígitos) y no admite duplicados.
  - Cada producto puede asociarse a uno o más proveedores, registrando su precio de costo de referencia.
  - No se permite eliminar un proveedor con órdenes de compra asociadas; en su lugar se inactiva, conservando la trazabilidad.

### RF-COM-02

- **Módulo:** Compras / Aprovisionamiento
- **Prioridad:** Must (Debe tener)
- **Descripción:** El sistema debe permitir generar órdenes de compra a un proveedor y exigir la aprobación del Gerente cuando el monto total supere un umbral configurable, antes de poder enviarse.
- **Criterios de aceptación:**
  - El sistema permite crear una orden de compra con proveedor, productos, cantidades y costos, calculando el total automáticamente.
  - Si el total supera el umbral configurado, la orden queda “pendiente de aprobación” y solo el Gerente puede aprobarla; por debajo del umbral, el Administrador puede enviarla.
  - Ninguna orden sobre el umbral se envía al proveedor sin la aprobación registrada del Gerente (con usuario y fecha).

### RF-COM-03

- **Módulo:** Compras / Aprovisionamiento
- **Prioridad:** Should (Debería tener)
- **Descripción:** El sistema debe permitir registrar la recepción de mercadería contra una orden de compra, validando lo recibido frente a lo solicitado y actualizando stock (con lote y vencimiento cuando aplique), costo y el estado de la orden.
- **Criterios de aceptación:**
  - La recepción referencia una orden de compra existente y muestra las cantidades pedidas frente a las recibidas, admitiendo recepciones parciales.
  - Al confirmar, el stock se incrementa (registrando lote y vencimiento si son perecibles) y se recalcula el costo promedio (RF-INV-02).
  - El estado de la orden se actualiza a recibida total o parcial según lo ingresado.

### RF-COM-04

- **Módulo:** Compras / Aprovisionamiento
- **Prioridad:** Could (Podría tener)
- **Descripción:** El sistema debe registrar las obligaciones de pago generadas por las compras a crédito y permitir su seguimiento (pendiente, parcial, pagada), enlazando con el flujo de caja.
- **Criterios de aceptación:**
  - Cada recepción con condición de pago a crédito genera una cuenta por pagar con su fecha de vencimiento.
  - El sistema permite registrar pagos totales o parciales y actualiza el saldo y el estado.
  - El sistema lista las cuentas por pagar pendientes y próximas a vencer, y el total adeudado por proveedor.

## Módulo: Finanzas / Contabilidad

### RF-FIN-01

- **Módulo:** Finanzas / Contabilidad
- **Prioridad:** Must (Debe tener)
- **Descripción:** El sistema debe calcular el margen bruto (ventas − costo de la mercadería vendida, a costo promedio) por producto, categoría y período, y presentar un estado de resultados básico.
- **Criterios de aceptación:**
  - El sistema calcula, para un período dado, las ventas netas, el costo de la mercadería vendida y el margen bruto.
  - El margen se desglosa por producto y por categoría, identificando los de mayor y menor rentabilidad.
  - El estado de resultados incorpora los gastos operativos (RF-FIN-02) para mostrar el resultado del período.

### RF-FIN-02

- **Módulo:** Finanzas / Contabilidad
- **Prioridad:** Should (Debería tener)
- **Descripción:** El sistema debe permitir registrar los gastos operativos (alquiler, servicios, personal, otros) clasificados por categoría y fecha, para integrarlos al estado de resultados y al flujo de caja.
- **Criterios de aceptación:**
  - El sistema permite registrar un gasto con monto, fecha, categoría y descripción; valida que el monto sea positivo.
  - Los gastos se pueden consultar y totalizar por categoría y por período.
  - Los gastos alimentan automáticamente el estado de resultados (RF-FIN-01) y el flujo de caja (RF-FIN-03).

### RF-FIN-03

- **Módulo:** Finanzas / Contabilidad
- **Prioridad:** Could (Podría tener)
- **Descripción:** El sistema debe consolidar los ingresos (ventas) y egresos (compras y gastos) en un flujo de caja por período, distinguiendo efectivo y transferencia, para dar visibilidad de la liquidez del negocio.
- **Criterios de aceptación:**
  - El sistema presenta, para un rango de fechas, los ingresos por ventas y los egresos por compras y gastos, con el saldo neto.
  - El flujo de caja distingue los movimientos en efectivo de los realizados por transferencia (Yape/Plin).
  - La información proviene automáticamente de ventas, recepciones y gastos, sin recaptura manual.

### RF-FIN-04

- **Módulo:** Finanzas / Contabilidad
- **Prioridad:** Could (Podría tener)
- **Descripción:** El sistema debe permitir al Gerente definir un presupuesto por categoría de gasto y período, y comparar automáticamente la ejecución real contra lo presupuestado, alertando las desviaciones.
- **Criterios de aceptación:**
  - El Gerente registra los montos presupuestados por categoría y período.
  - El sistema compara el gasto real acumulado contra el presupuesto y muestra la desviación en monto y porcentaje.
  - El sistema alerta cuando una categoría supera, o está por superar, su presupuesto.

## Módulo: Recursos Humanos

### RF-RH-01

- **Módulo:** Recursos Humanos
- **Prioridad:** Must (Debe tener)
- **Descripción:** El sistema debe mantener un maestro de empleados con datos personales, cargo, tipo de contrato y remuneración, separado de la cuenta de usuario de acceso y vinculado a ella.
- **Criterios de aceptación:**
  - El sistema permite registrar, editar e inactivar empleados con datos personales, cargo, fecha de ingreso y remuneración base; el DNI se valida y no admite duplicados.
  - Cada empleado puede vincularse a una cuenta de usuario (cajero, administrador o gerente), manteniendo separados el dato laboral y el de acceso.
  - No se permite eliminar un empleado con historial; se inactiva, conservando sus registros de asistencia y planilla.

### RF-RH-02

- **Módulo:** Recursos Humanos
- **Prioridad:** Should (Debería tener)
- **Descripción:** El sistema debe registrar las entradas y salidas de los empleados para controlar la jornada efectiva y calcular las horas trabajadas, tardanzas y ausencias por período.
- **Criterios de aceptación:**
  - El sistema permite registrar marcas de entrada y salida por empleado, con fecha y hora.
  - El sistema calcula las horas trabajadas por período y señala tardanzas o ausencias respecto al horario esperado.
  - El control de asistencia es independiente del turno de caja y consultable por el Administrador y el Gerente.

### RF-RH-03

- **Módulo:** Recursos Humanos
- **Prioridad:** Should (Debería tener)
- **Descripción:** El sistema debe calcular la planilla del período por empleado a partir de su remuneración y la asistencia registrada, generando el detalle de pago.
- **Criterios de aceptación:**
  - El sistema calcula la remuneración del período considerando el sueldo base y la asistencia registrada (RF-RH-02).
  - El cálculo contempla descuentos y, cuando corresponda, montos adicionales, mostrando el neto a pagar.
  - La planilla generada queda registrada por período y es consultable y exportable.

### RF-RH-04

- **Módulo:** Recursos Humanos
- **Prioridad:** Could (Podría tener)
- **Descripción:** El sistema debe permitir registrar evaluaciones periódicas de desempeño por empleado sobre un conjunto de criterios predefinidos, calificados en una escala de 1 a 5, calculando un puntaje resultante y registrando comentarios, para ser revisadas y aprobadas por el Gerente. Los criterios transversales aplican a todo el personal: (1) Puntualidad y asistencia, (2) Atención al cliente, (3) Trabajo en equipo y actitud, (4) Responsabilidad y cumplimiento de normas, (5) Honestidad e integridad y (6) Manejo de inventario y orden. Adicionalmente, el criterio (7) Exactitud en caja aplica únicamente a los empleados con rol Cajero.
- **Criterios de aceptación:**
  - El sistema registra una evaluación por empleado y período calificando cada criterio en una escala de 1 a 5; para los empleados con rol Cajero se incluye el criterio “Exactitud en caja”, y para el resto solo se consideran los seis criterios transversales.
  - El sistema calcula automáticamente el puntaje resultante de la evaluación como el promedio de los criterios aplicables y permite registrar comentarios.
  - El Gerente revisa y aprueba la evaluación, que queda asociada al empleado con fecha y responsable; una vez aprobada no puede modificarse.
  - El sistema muestra el historial de evaluaciones por empleado y permite comparar su puntaje entre períodos.

