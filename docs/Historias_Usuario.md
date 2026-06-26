# Historias de Usuario del ERP – Galax

20 historias de usuario, trazables 1:1 con los RF (US-VEN-01 ↔ RF-VEN-01, etc.). Estructura: Rol / Característica / Razón, y por cada escenario: Contexto, Evento y Resultado esperado.

## US-VEN-01  ·  (trazable a RF-VEN-01)

- **Rol:** Como un Administrador.
- **Característica:** Necesito gestionar un programa de fidelización que acumule puntos por las compras de los clientes y permita canjearlos como descuento.
- **Razón:** Con la finalidad de incentivar la recompra de los clientes frecuentes del minimarket.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Configuración de la regla de puntos | En caso que el Administrador defina la tasa de acumulación y la equivalencia de canje | cuando guarde la configuración del programa | el sistema aplica la nueva regla a las compras futuras sin alterar los puntos ya acumulados. |
| 2 | Acumulación de puntos en una venta | En caso que una venta se asocie a un cliente registrado | cuando se cobre la venta | el sistema actualiza automáticamente el saldo de puntos del cliente y lo muestra en su ficha. |
| 3 | Canje con saldo insuficiente | En caso que el cliente no tenga puntos suficientes para el canje solicitado | cuando el cajero intente aplicar el canje | el sistema rechaza la operación e impide canjear más puntos de los disponibles. |

## US-VEN-02  ·  (trazable a RF-VEN-02)

- **Rol:** Como un Administrador.
- **Característica:** Necesito configurar promociones por categoría, combos o volumen con vigencia por fechas, que se apliquen automáticamente al ticket.
- **Razón:** Con la finalidad de impulsar las ventas sin depender de cálculos manuales del cajero.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Promoción vigente aplicada automáticamente | En caso que el ticket cumpla las condiciones de una promoción dentro de su rango de vigencia | cuando se registren los productos en la venta | el sistema aplica el descuento automáticamente y lo refleja en el total. |
| 2 | Promoción fuera de vigencia | En caso que la fecha actual esté fuera del rango de vigencia de la promoción | cuando se registre la venta | el sistema no aplica la promoción al ticket. |
| 3 | Registro de la promoción aplicada | En caso que una venta reciba una promoción | cuando se confirme la venta | el sistema guarda la promoción aplicada en el detalle de la venta para auditoría y reportes. |

## US-VEN-03  ·  (trazable a RF-VEN-03)

- **Rol:** Como un Administrador.
- **Característica:** Necesito que los clientes se clasifiquen automáticamente en segmentos según su frecuencia y monto de compra.
- **Razón:** Con la finalidad de dirigir acciones comerciales diferenciadas a cada tipo de cliente.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Definición de criterios de segmento | En caso que el Administrador establezca los umbrales de frecuencia y monto de cada segmento | cuando guarde los criterios | el sistema los utiliza como base para clasificar a los clientes. |
| 2 | Reclasificación periódica | En caso que cambie el comportamiento de compra de un cliente | cuando el sistema recalcule los segmentos en el período definido | el sistema actualiza el segmento del cliente y lo muestra en su ficha. |
| 3 | Listado por segmento | N/A | cuando el Administrador filtre clientes por un segmento | el sistema lista los clientes que pertenecen a ese segmento para campañas o reportes. |

## US-VEN-04  ·  (trazable a RF-VEN-04)

- **Rol:** Como un Gerente.
- **Característica:** Necesito definir metas de venta por período y hacer seguimiento del avance real frente a la meta.
- **Razón:** Con la finalidad de monitorear el cumplimiento de los objetivos comerciales del negocio.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Registro de una meta | En caso que el Gerente defina el período, el alcance y el monto objetivo | cuando guarde la meta | el sistema la registra y queda disponible para su seguimiento. |
| 2 | Cálculo del avance | En caso que existan ventas registradas dentro del período de la meta | cuando se consulte el seguimiento | el sistema calcula el avance acumulado en monto y porcentaje respecto a la meta. |
| 3 | Estado de la meta al cierre | En caso que finalice el período de la meta | cuando se evalúe su cumplimiento | el sistema señala la meta como cumplida, en riesgo o no cumplida. |

## US-INV-01  ·  (trazable a RF-INV-01)

- **Rol:** Como un Administrador.
- **Característica:** Necesito registrar el lote y la fecha de vencimiento de los productos perecibles y que la salida de stock siga la lógica FEFO.
- **Razón:** Con la finalidad de controlar los vencimientos y reducir las pérdidas por productos vencidos.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Ingreso de producto perecible | En caso que se ingrese un producto perecible sin lote o sin fecha de vencimiento | cuando se intente guardar el ingreso | el sistema impide el registro hasta que ambos datos sean capturados. |
| 2 | Salida FEFO en la venta | En caso que un producto tenga varios lotes con distinta fecha de vencimiento | cuando se venda una unidad | el sistema descuenta primero el lote con vencimiento más próximo. |
| 3 | Alerta de vencimiento | En caso que existan lotes con vencimiento menor o igual a 30 días o ya vencidos | cuando se consulten las alertas | el sistema los lista e impide la venta de los lotes ya vencidos. |

## US-INV-02  ·  (trazable a RF-INV-02)

- **Rol:** Como un Administrador.
- **Característica:** Necesito que el sistema calcule el costo promedio ponderado de cada producto y valorice el inventario a ese costo.
- **Razón:** Con la finalidad de conocer el valor real del inventario y sustentar el cálculo de márgenes.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Recálculo del costo al recibir mercadería | En caso que se reciba una compra de un producto con stock previo | cuando se confirme la recepción | el sistema recalcula el costo promedio ponderado considerando el stock anterior y el nuevo ingreso. |
| 2 | Valorización del inventario | N/A | cuando se consulte el inventario valorizado a una fecha | el sistema muestra el valor total del stock a costo promedio. |
| 3 | Costo para el margen | En caso que se calcule el margen de una venta | cuando se genere el estado de resultados | el sistema utiliza el costo promedio como costo de la mercadería vendida. |

## US-INV-03  ·  (trazable a RF-INV-03)

- **Rol:** Como un Administrador.
- **Característica:** Necesito registrar bajas de inventario por merma, vencimiento o daño indicando el motivo y el responsable.
- **Razón:** Con la finalidad de mantener el stock exacto y cuantificar las pérdidas del negocio.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Registro de una baja | En caso que se registre una baja sin indicar el motivo | cuando se intente confirmar | el sistema impide guardar la baja hasta que se especifique el motivo. |
| 2 | Afectación de stock y lote | En caso que la baja corresponda a un producto con lotes | cuando se confirme la baja | el sistema disminuye el stock y descuenta del lote correspondiente. |
| 3 | Reporte de pérdidas | N/A | cuando se consulte el reporte de bajas del período | el sistema muestra las bajas valorizadas a costo y agrupadas por motivo. |

## US-INV-04  ·  (trazable a RF-INV-04)

- **Rol:** Como un Administrador.
- **Característica:** Necesito que el sistema sugiera cantidades de reposición según la rotación histórica de cada producto.
- **Razón:** Con la finalidad de reponer en función de la demanda real y evitar quiebres o sobrestock.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Cálculo del consumo promedio | En caso que exista historial de ventas de un producto en el período configurado | cuando se solicite la sugerencia | el sistema calcula su consumo promedio. |
| 2 | Cantidad sugerida | En caso que se conozca el consumo promedio y el stock actual | cuando se genere la sugerencia | el sistema propone una cantidad de reposición para cubrir el horizonte definido. |
| 3 | Uso en una orden de compra | En caso que el Administrador acepte la sugerencia | cuando genere la orden de compra | el sistema toma la cantidad sugerida como base de la orden. |

## US-COM-01  ·  (trazable a RF-COM-01)

- **Rol:** Como un Administrador.
- **Característica:** Necesito gestionar un maestro de proveedores y asociarlos a los productos que abastecen.
- **Razón:** Con la finalidad de dar trazabilidad al aprovisionamiento del minimarket.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Registro de proveedor | En caso que se ingrese un RUC inválido o duplicado | cuando se intente guardar el proveedor | el sistema rechaza el registro e informa el error. |
| 2 | Asociación producto–proveedor | En caso que un producto se asocie a un proveedor | cuando se registre la relación | el sistema guarda el precio de costo de referencia por proveedor. |
| 3 | Inactivación de proveedor con historial | En caso que un proveedor tenga órdenes de compra asociadas | cuando se intente eliminarlo | el sistema impide la eliminación y solo permite inactivarlo, conservando la trazabilidad. |

## US-COM-02  ·  (trazable a RF-COM-02)

- **Rol:** Como un Administrador.
- **Característica:** Necesito generar órdenes de compra a los proveedores y enviarlas según el nivel de aprobación requerido.
- **Razón:** Con la finalidad de controlar el gasto en compras y respetar los niveles de autorización.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Generación de la orden | En caso que se seleccione un proveedor y se detallen productos y cantidades | cuando se cree la orden | el sistema calcula el total automáticamente. |
| 2 | Aprobación del Gerente por umbral | En caso que el total de la orden supere el umbral configurado | cuando se intente enviarla | el sistema la deja pendiente de aprobación y solo permite que el Gerente la apruebe. |
| 3 | Envío de orden bajo el umbral | En caso que el total no supere el umbral configurado | cuando el Administrador la envíe | el sistema permite el envío sin aprobación del Gerente. |

## US-COM-03  ·  (trazable a RF-COM-03)

- **Rol:** Como un Administrador.
- **Característica:** Necesito registrar la recepción de mercadería contra la orden de compra y actualizar el stock y el costo.
- **Razón:** Con la finalidad de validar lo recibido frente a lo pedido y mantener el inventario al día.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Recepción parcial | En caso que se reciba una cantidad menor a la solicitada | cuando se confirme la recepción | el sistema registra la recepción parcial y muestra las cantidades pedidas frente a las recibidas. |
| 2 | Actualización de stock y costo | En caso que los productos recibidos sean perecibles | cuando se confirme la recepción | el sistema incrementa el stock con lote y vencimiento y recalcula el costo promedio. |
| 3 | Actualización del estado de la orden | En caso que se complete la cantidad solicitada | cuando se confirme la recepción | el sistema actualiza el estado de la orden a recibida. |

## US-COM-04  ·  (trazable a RF-COM-04)

- **Rol:** Como un Administrador.
- **Característica:** Necesito controlar las cuentas por pagar generadas por las compras a crédito.
- **Razón:** Con la finalidad de hacer seguimiento de las deudas con proveedores y sus vencimientos.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Generación de la cuenta por pagar | En caso que una recepción tenga condición de pago a crédito | cuando se confirme la recepción | el sistema genera una cuenta por pagar con su fecha de vencimiento. |
| 2 | Registro de pago parcial | En caso que se abone un pago parcial a una cuenta | cuando se registre el pago | el sistema actualiza el saldo y el estado de la cuenta. |
| 3 | Cuentas próximas a vencer | N/A | cuando se consulte el módulo de cuentas por pagar | el sistema lista las cuentas pendientes y próximas a vencer y el total adeudado por proveedor. |

## US-FIN-01  ·  (trazable a RF-FIN-01)

- **Rol:** Como un Gerente.
- **Característica:** Necesito consultar el margen bruto por producto, categoría y período en un estado de resultados.
- **Razón:** Con la finalidad de conocer la rentabilidad real del negocio y tomar decisiones.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Cálculo del margen del período | En caso que existan ventas y costos registrados en el período | cuando se genere el estado de resultados | el sistema calcula las ventas netas, el costo de la mercadería vendida y el margen bruto. |
| 2 | Desglose por categoría | N/A | cuando se consulte el margen | el sistema lo desglosa por producto y categoría, identificando los de mayor y menor rentabilidad. |
| 3 | Incorporación de gastos | En caso que existan gastos operativos registrados en el período | cuando se genere el estado de resultados | el sistema los incorpora para mostrar el resultado del período. |

## US-FIN-02  ·  (trazable a RF-FIN-02)

- **Rol:** Como un Administrador.
- **Característica:** Necesito registrar y categorizar los gastos operativos del negocio.
- **Razón:** Con la finalidad de integrarlos al estado de resultados y al flujo de caja.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Registro de gasto | En caso que se registre un gasto con monto no positivo | cuando se intente guardar | el sistema rechaza el registro. |
| 2 | Totalización por categoría | N/A | cuando se consulten los gastos de un período | el sistema los totaliza por categoría. |
| 3 | Integración con finanzas | En caso que se registre un gasto | cuando se generen los reportes financieros | el sistema lo refleja en el estado de resultados y en el flujo de caja. |

## US-FIN-03  ·  (trazable a RF-FIN-03)

- **Rol:** Como un Gerente.
- **Característica:** Necesito consultar un flujo de caja consolidado de ingresos y egresos por período.
- **Razón:** Con la finalidad de tener visibilidad de la liquidez del negocio.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Consolidación del período | En caso que existan ventas, compras y gastos en el rango de fechas | cuando se consulte el flujo de caja | el sistema muestra los ingresos, los egresos y el saldo neto. |
| 2 | Distinción por medio de pago | N/A | cuando se muestre el flujo de caja | el sistema distingue los movimientos en efectivo de los realizados por transferencia. |
| 3 | Origen automático de datos | En caso que se registren nuevas ventas, recepciones o gastos | cuando se actualice el flujo de caja | el sistema toma la información automáticamente sin recaptura manual. |

## US-FIN-04  ·  (trazable a RF-FIN-04)

- **Rol:** Como un Gerente.
- **Característica:** Necesito definir un presupuesto por categoría y período y controlar su ejecución.
- **Razón:** Con la finalidad de controlar el gasto y detectar desviaciones a tiempo.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Definición del presupuesto | En caso que el Gerente registre los montos presupuestados por categoría y período | cuando guarde el presupuesto | el sistema lo registra como base de comparación. |
| 2 | Comparación con la ejecución real | N/A | cuando se consulte el control presupuestal | el sistema compara el gasto real contra el presupuesto y muestra la desviación en monto y porcentaje. |
| 3 | Alerta de desviación | En caso que una categoría supere o esté por superar su presupuesto | cuando se actualice el gasto | el sistema genera una alerta de desviación. |

## US-RH-01  ·  (trazable a RF-RH-01)

- **Rol:** Como un Administrador.
- **Característica:** Necesito gestionar un maestro de empleados con sus datos laborales, vinculado a la cuenta de usuario.
- **Razón:** Con la finalidad de separar la información del personal de las credenciales de acceso.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Registro de empleado | En caso que se ingrese un DNI inválido o duplicado | cuando se intente guardar el empleado | el sistema rechaza el registro. |
| 2 | Vínculo con cuenta de usuario | En caso que un empleado se vincule a una cuenta de usuario | cuando se guarde la relación | el sistema mantiene separados el dato laboral y el de acceso. |
| 3 | Inactivación con historial | En caso que un empleado tenga historial laboral | cuando se intente eliminarlo | el sistema impide la eliminación y solo permite inactivarlo. |

## US-RH-02  ·  (trazable a RF-RH-02)

- **Rol:** Como un Administrador.
- **Característica:** Necesito registrar la asistencia de los empleados y calcular sus horas trabajadas.
- **Razón:** Con la finalidad de controlar la jornada efectiva y sustentar la planilla.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Registro de marcas | En caso que un empleado registre su entrada y salida | cuando se guarde la marca | el sistema la almacena con fecha y hora. |
| 2 | Cálculo de horas y tardanzas | N/A | cuando se consulte la asistencia de un período | el sistema calcula las horas trabajadas y señala tardanzas o ausencias. |
| 3 | Independencia del turno de caja | N/A | cuando el Administrador o el Gerente consulten la asistencia | el sistema la muestra de forma independiente del turno de caja del POS. |

## US-RH-03  ·  (trazable a RF-RH-03)

- **Rol:** Como un Administrador.
- **Característica:** Necesito calcular la planilla del período a partir de la remuneración y la asistencia.
- **Razón:** Con la finalidad de generar el detalle de pago de cada empleado.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Cálculo de la remuneración | En caso que exista asistencia registrada del empleado en el período | cuando se genere la planilla | el sistema calcula la remuneración considerando el sueldo base y la asistencia. |
| 2 | Descuentos y adicionales | En caso que correspondan descuentos o montos adicionales | cuando se calcule la planilla | el sistema los aplica y muestra el neto a pagar. |
| 3 | Registro y exportación | N/A | cuando se cierre la planilla del período | el sistema la registra y permite consultarla y exportarla. |

## US-RH-04  ·  (trazable a RF-RH-04)

- **Rol:** Como un Gerente.
- **Característica:** Necesito evaluar el desempeño de los empleados sobre criterios predefinidos en una escala de 1 a 5.
- **Razón:** Con la finalidad de medir y dar seguimiento al rendimiento del personal.

| # | Criterio de aceptación (Título) | Contexto | Evento | Resultado / Comportamiento esperado |
|---|---|---|---|---|
| 1 | Criterios según el rol | En caso que el empleado evaluado tenga rol Cajero | cuando se registre la evaluación | el sistema incluye el criterio 'Exactitud en caja' además de los seis transversales; para los demás roles solo considera los transversales. |
| 2 | Cálculo del puntaje | En caso que se califiquen todos los criterios aplicables | cuando se guarde la evaluación | el sistema calcula el puntaje como el promedio de los criterios y permite registrar comentarios. |
| 3 | Aprobación del Gerente | En caso que la evaluación sea aprobada por el Gerente | cuando se confirme la aprobación | el sistema la asocia al empleado con fecha y responsable y la bloquea para edición. |
| 4 | Historial y comparación | N/A | cuando se consulte el historial de un empleado | el sistema muestra sus evaluaciones y permite comparar el puntaje entre períodos. |

