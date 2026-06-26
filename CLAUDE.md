# Proyecto: ERP Galax (migración desde TPS)

## Qué es esto
Sistema para el minimarket "Galax" (Trujillo, Perú), frente a la UPAO.
Partimos de un TPS terminado y NO lo modificamos sin indicación: vamos a
construir un ERP que lo extiende. Curso: Sistemas Empresariales (UPAO),
docente Elías Santa Cruz.

## Tu rol
Actúa como Senior Software Architect y desarrollador full-stack. Explica
decisiones de diseño con criterio, propón antes de ejecutar cambios grandes,
y comenta en español la lógica de los métodos complejos.

## Estado actual
- El TPS está TERMINADO y es la línea base ACEPTADA. Sus simplificaciones
  (p. ej. el cajero aplica descuentos sin PIN) son decisiones deliberadas,
  NO defectos. No las "corrijas".
- **Base de datos del ERP: DISEÑADA E IMPLEMENTADA.** Recorrimos los 3 niveles:
  ER conceptual → esquema lógico (docs/Modelo_Datos_ERP.md) → esquema físico
  SQL (sql/esquema.sql, 18 tablas + vista + semillas), ya ejecutado y verificado
  en PostgreSQL 15.3.
- Alcance de la BD: base completa del TPS (10 tablas migradas a relacional) +
  los 5 RF "Must" (INV-01, COM-01, COM-02, FIN-01, RH-01). Convenciones en
  docs/Modelo_Datos_ERP.md (español snake_case, SERIAL, DECIMAL, borrado lógico,
  categoria como tabla, 3 roles, empleado separado de usuario).
- La BD corre en Docker (docker-compose.yml, Postgres 15.3, puerto host 5433);
  cliente: TablePlus; ER presentable: sql/galax_erp.dbml para dbdiagram.io.
- **Interfaces (mockups): EN CURSO.** Diseñamos antes de codificar, con mockups
  de alta fidelidad (espejo 1:1 para la futura vista Swing) cotejados contra los
  criterios de cada RF y el esquema físico. Listo: el marco (navegación RBAC
  unificada de 3 niveles), los dashboards y las 7 pantallas Must; exportados a
  /docs/mockups (*.html + index.html). En curso: los Should/Could por módulo
  (siguiente: POS extendido).
- PENDIENTE: terminar el diseño de los Should/Could; re-ejecutar esquema.sql en
  el Postgres vivo al cerrar el diseño (hay cambios acumulados aún no aplicados:
  orden_compra con observacion + estado RECHAZADA); migrar los datos de
  /data/*.txt a la BD; y el código del ERP (Java) — aún sin escribir.

## Arquitectura y reglas de oro
- Patrón MVC estricto: separar lógica de negocio, vista y persistencia.
- Vista: Java Swing.
- TPS actual: persistencia en archivos planos .txt (CSV) en /data.
- ERP: la persistencia MIGRA a base de datos relacional PostgreSQL.
  Motivos (del informe AS-IS): falta de rollback, precisión de punto
  flotante en montos, búsqueda O(N), concurrencia y reescritura de archivos.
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
- /galax-tps  → código del TPS (Java, MVC).
- /data       → archivos .txt del TPS (datos fuente para la futura migración).
- /sql        → esquema PostgreSQL del ERP (esquema.sql) y modelo para
                dbdiagram.io (galax_erp.dbml).
- /docs       → informe ERP, 20 HU, AS-IS, modelo de datos, guías y el
                mapa/especificación de pantallas.
- /docs/mockups → mockups HTML de las interfaces (espejo para Swing) + index.html.
- docker-compose.yml → Postgres 15.3 en Docker para correr la BD localmente.
- /.claude    → configuración de Claude Code.

## Documentos de referencia (léelos cuando sea relevante)
- docs/AS-IS_y_capacidades.md → auditoría real del TPS (inventario de
  capacidades + puntos de dolor por área). Vigente: el TPS no ha cambiado.
- docs/ (informe) → alcance, los 20 RF (versión nueva con rol Gerente) y RNF.
- docs/ (Excel HU) → las 20 historias de usuario, trazables 1:1 con los RF.
- docs/Modelo_Datos_ERP.md → diccionario de datos del ERP (esquema lógico) y
  las convenciones de diseño de la BD. Fuente de verdad del modelo de datos.
- sql/esquema.sql → DDL físico ejecutable (PostgreSQL), espejo del diccionario.
- docs/Mapa_Pantallas_ERP.md → inventario de pantallas por módulo, rol y prioridad.
- docs/Interfaces_ERP.md → especificación de las pantallas diseñadas (sistema de
  diseño, navegación RBAC, dashboards y las 7 Must con su trazabilidad).
- docs/Levantar_BD_Docker.md → cómo levantar la BD (Docker + TablePlus) y datos
  de conexión.

## Cómo trabajamos
- Una sesión de Claude Code por módulo o tarea grande.
- Antes de un cambio amplio: propón un plan corto y espera mi visto bueno.
- Al diseñar pantallas: cotéjalas contra los criterios de aceptación del RF y el
  esquema físico (sql/esquema.sql); no inventes campos que no estén en la BD.
- No reintroduzcas como "mejoras" las simplificaciones deliberadas del TPS.
- La migración de datos .txt → SQL es un riesgo clave: cuando llegue, validar
  totales de control y cargar primero datos maestros, luego transaccionales.