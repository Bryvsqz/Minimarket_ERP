# Finanzas del ERP Galax — Libros contables y módulo Fiscal

> Explicación detallada de las dos pestañas **menos evidentes** del módulo
> Finanzas: **Libros** (libro de ventas y de compras) y **Fiscal** (IGV, renta,
> balance e indicadores). Documento pensado para la sustentación: además de *qué*
> muestra cada pantalla, explica *de dónde sale cada cifra*, con qué fórmula y con
> qué supuestos. Complementa [Arquitectura_ERP.md](Arquitectura_ERP.md) y se apoya
> en el diccionario de datos de [Modelo_Datos_ERP.md](Modelo_Datos_ERP.md).

---

## 1. El principio: contabilidad **derivada**, no declarativa

Estas dos pantallas son **agregados de nota** (funcionalidad opcional que suma
puntaje): no son un sistema contable formal. La decisión de diseño —acordada con
el docente— fue **no** implementar libro mayor, asientos ni **partida doble**.

En su lugar, todo se **calcula a partir de datos que el sistema ya capturó** en su
operación normal: ventas cobradas, recepciones de mercadería, gastos, inventario y
cuentas por pagar. De ahí el nombre **contabilidad derivada**: ninguna de estas
cifras se teclea aparte; todas se deducen de la operación real.

Dos consecuencias que conviene tener claras al presentar:

1. **Son cifras de gestión, no declarativas.** Sirven para que Administrador y
   Gerente **entiendan y decidan** (cuánto IGV se debería pagar, si el mes fue
   rentable, qué tan endeudado está el negocio). **No** son la declaración oficial
   que se presenta a la SUNAT.
2. **Los precios del minimarket son finales** (ya incluyen IGV). Por eso la base
   imponible y el IGV no se guardan por separado: se **derivan** del total.

---

## 2. Glosario de conceptos

| Concepto | Qué es | En el sistema |
|---|---|---|
| **IGV** | Impuesto General a las Ventas (Perú). Tasa **18 %** por defecto. | `parametro.tasa_igv` (0.18) |
| **Base imponible** | El valor de venta **sin** IGV. | Derivada: `total / (1 + tasa)` |
| **Precio final** | Lo que paga el cliente, IGV incluido. | Es el `total` que guarda cada venta |
| **Débito fiscal** | IGV que el negocio **cobró** en sus ventas. | Σ IGV del libro de ventas |
| **Crédito fiscal** | IGV que el negocio **pagó** en sus compras. | Σ IGV del libro de compras |
| **Renta** | Impuesto a la ganancia. Tasa **29.5 %** por defecto (régimen general). | `parametro.tasa_renta` (0.295) |
| **Resultado operativo** | Margen bruto del período − gastos operativos. | Viene del *Estado de resultados* |
| **Activo / Pasivo / Patrimonio** | Lo que se tiene / se debe / la diferencia. | Inventario / cuentas por pagar |
| **ROI / ROE** | Rentabilidad sobre el activo / sobre el patrimonio. | Indicadores derivados |

> Las **tasas viven en la tabla `parametro`** y son configurables sin tocar
> código. Los valores por defecto (18 % IGV, 29.5 % renta) son los del régimen
> general peruano; según el régimen tributario real del negocio podrían cambiarse.

---

## 3. Pestaña **Libros**

Muestra, para el período elegido, dos registros en paralelo. Ambos tienen las
mismas columnas: **Fecha · Documento · Tercero · Base (S/) · IGV (S/) · Total (S/)**,
y un pie con el conteo de registros y los totales de base, IGV y total.

### 3.1 Libro de ventas
- **Fuente:** las **ventas cobradas** del período (los tickets del POS).
- **Documento:** el correlativo del ticket de venta.
- **Tercero:** el cliente (o "CLIENTE VARIOS" si la venta fue sin identificar).

### 3.2 Libro de compras
- **Fuente:** las **recepciones de mercadería** del período (lo que efectivamente
  ingresó al almacén desde las órdenes de compra).
- **Documento:** la referencia de la orden/recepción (p. ej. `OC-n / REC-m`).
- **Tercero:** el proveedor, precedido de su **RUC**.

### 3.3 Cómo se derivan la base y el IGV

Como el `total` ya trae el IGV incluido, cada línea lo separa así:

```
base = total / (1 + tasa)      (redondeado a 2 decimales)
IGV  = total − base
```

**Ejemplo** con tasa 18 % y un total de **S/ 118.00**:

```
base = 118.00 / 1.18 = 100.00
IGV  = 118.00 − 100.00 = 18.00
```

> **Nota de redondeo:** la base se redondea **por documento** (a 2 decimales) y
> luego se suman las líneas. Frente a calcular el IGV sobre el gran total, esto
> puede producir diferencias de **céntimos**. Es esperable y correcto para una
> vista de gestión.

### 3.4 Qué **no** es
Aunque se parece al *Registro de Ventas* y *Registro de Compras* del PLE (SUNAT),
**no** es ese libro formal: es un agregado de gestión derivado de la operación. No
sustituye la contabilidad oficial del negocio.

---

## 4. Pestaña **Fiscal**

Tres tarjetas apiladas, todas para el período elegido.

### 4.1 IGV del período

Cruza lo cobrado contra lo pagado:

```
Débito fiscal  = Σ IGV de las ventas   (IGV que cobré)
Crédito fiscal = Σ IGV de las compras  (IGV que pagué)
Saldo          = Débito − Crédito
```

- **Saldo positivo → "IGV a pagar"**: cobraste más IGV del que pagaste; la
  diferencia le corresponde a la SUNAT.
- **Saldo negativo → "Saldo a favor"**: pagaste más IGV del que cobraste; ese
  crédito se **arrastra** a períodos siguientes.

**Ejemplo:** débito S/ 500, crédito S/ 300 → **IGV a pagar S/ 200**.

### 4.2 Renta estimada

Parte del **resultado operativo** del período (que proviene del *Estado de
resultados*: margen bruto − gastos):

```
renta         = resultado × tasa_renta   SOLO si el resultado es positivo
utilidad neta = resultado − renta
```

- Si el período **da pérdida** (resultado ≤ 0), la renta estimada es **0** (no se
  "gana" crédito por perder).
- **Ejemplo:** resultado S/ 1,000 → renta = 1,000 × 29.5 % = **S/ 295** →
  utilidad neta = **S/ 705**.

> Es una **estimación de gestión** por período, no la Declaración Jurada Anual de
> renta (que se calcula sobre el ejercicio completo y con reglas adicionales).

### 4.3 Balance simplificado

Una foto mínima y honesta con lo que el sistema conoce:

```
Activo     = inventario valorizado a costo promedio
Pasivo     = saldo de cuentas por pagar
Patrimonio = Activo − Pasivo
```

> **Limitación clave (decirla en la sustentación):** el **activo y el pasivo son la
> foto ACTUAL** (stock y deudas de hoy), mientras que la **utilidad es del período
> elegido**. No es un balance general formal: faltarían caja/bancos, activos fijos,
> capital social, etc. Es deliberadamente un balance *reducido*.

### 4.4 Indicadores ROI / ROE

```
ROI = utilidad neta / activo      × 100   (%)
ROE = utilidad neta / patrimonio  × 100   (%)
```

- **ROI** (*Return on Investment*): cuánto rinde lo invertido en **inventario**.
- **ROE** (*Return on Equity*): cuánto rinde el **patrimonio** (lo "propio").
- Se muestran con 1 decimal. Si el **activo es 0** (ROI) o el **patrimonio ≤ 0**
  (ROE), el indicador no es representativo y se muestra como "—".

**Ejemplo:** utilidad neta S/ 705, activo S/ 10,000, pasivo S/ 4,000
(→ patrimonio S/ 6,000): **ROI = 7.1 %**, **ROE = 11.8 %**.

---

## 5. Trazabilidad: de dónde sale cada cifra

| Cifra | Fuente en el sistema |
|---|---|
| Libro de ventas | Ventas cobradas del período (`venta` / `item_venta`) |
| Libro de compras | Recepciones del período (`recepcion` / `detalle_recepcion`) |
| Base e IGV (ambos libros) | Derivados del `total` con `tasa_igv` |
| Débito fiscal | Suma del IGV del libro de ventas |
| Crédito fiscal | Suma del IGV del libro de compras |
| Resultado operativo | *Estado de resultados* del período (margen bruto − gastos) |
| Activo (inventario a costo) | `producto.costo_promedio` × stock (valorización) |
| Pasivo (cuentas por pagar) | Saldo de `cuenta_por_pagar` |
| Tasas (IGV, renta) | Tabla `parametro` (`tasa_igv`, `tasa_renta`) |

Todo el cálculo vive en el **controlador** `FinanzasController`
(`libroVentas`, `libroCompras`, `informeIgv`, `indicadoresFinancieros`); las
vistas `LibrosContablesPanel` y `FiscalPanel` solo lo presentan. Ambas permiten
**exportar** el resultado a PDF/Excel.

---

## 6. Supuestos y limitaciones (resumen para defender el diseño)

- **Sin partida doble ni libro mayor**, por decisión del docente: es contabilidad
  **derivada**, no un sistema contable formal.
- **Cifras de gestión, no declarativas**: no reemplazan lo que se presenta a SUNAT.
- **Un solo régimen de IGV** (18 %, parametrizable); no se modelan operaciones
  exoneradas/inafectas, detracciones ni percepciones.
- **Renta solo sobre utilidad positiva**; la anual real usa reglas adicionales.
- **Balance reducido** que mezcla foto actual (activo/pasivo) con utilidad del
  período; no es un balance general completo.
- **Redondeo por documento** en los libros → posibles diferencias de céntimos
  frente al cálculo sobre el gran total.

---

## 7. Relación con los requerimientos

Libros y Fiscal materializan la parte **derivada** de Finanzas: se apoyan en
**RF-FIN-01** (margen y rentabilidad a partir del costo promedio) y **RF-FIN-03**
(reportes contables/financieros derivados de ventas, compras y gastos). Al no
requerir tablas nuevas —se calculan sobre datos existentes— encajan como
**agregados de nota** que enriquecen el módulo sin desviarse del alcance de los RF.
Ver el detalle de los requerimientos en
[Requerimientos_Funcionales.md](Requerimientos_Funcionales.md).
