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
- **Datos del TPS YA migrados** (.txt → BD) y verificados con totales de control
  (galax.erp.migracion.MigradorTPS, operación de un solo uso ya ejecutada).
- **Código — Fase A HECHA y verificada** (repo Git, rama main). En galax.erp.*:
  `persistencia` (ConnectionManager, BaseDAO con transacción ACID,
  PersistenciaException), `dominio` (34 POJOs con BigDecimal y validaciones en
  setters, espejo del esquema), DAOs de inserción (migración).
- **Interfaces:** 43 mockups HTML en /docs/mockups (espejo 1:1 para Swing) +
  index.html. Diseño cerrado (marco RBAC de 3 niveles, dashboards, las 7 Must y
  los Should/Could por módulo).
- **EN CURSO:** hacer crecer el TPS módulo por módulo (Camino A) — reconectar lo
  existente a la BD y añadir los módulos nuevos. Guía: docs/Continuar_ERP_Modulos.md.

## Arquitectura y reglas de oro
- **Camino A (cómo crece el sistema):** el TPS evoluciona in-place hacia el ERP —
  UN solo programa, UNA sola BD. Las clases del TPS SE MODIFICAN para reconectarlas
  a PostgreSQL; los módulos nuevos se añaden. La capa ERP vive en el sub-paquete
  `galax.erp.*` (dominio en BigDecimal + persistencia JDBC); las entidades viejas
  del TPS (en `galax.model.entities`, con double sobre archivos) se jubilan a
  medida que cada módulo se reconecta. Se mantiene el sub-paquete `erp` durante la
  transición para que ambas versiones convivan sin colisión de nombres.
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
- /galax-tps  → código Java (MVC). El TPS en `galax.*` y la capa ERP en
                `galax.erp.*` (dominio BigDecimal + persistencia JDBC + migración).
                Jars en /galax-tps/lib (FlatLaf + driver PostgreSQL);
                compilados en /galax-tps/out (ignorados por Git).
- /data       → archivos .txt del TPS (datos fuente, YA migrados a la BD).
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
- docs/Levantar_BD_Docker.md → cómo levantar la BD (Docker + TablePlus), datos de
  conexión y cómo compilar/ejecutar (build/run sin Maven).
- docs/Continuar_ERP_Modulos.md → guía del Camino A: recorrido módulo por módulo
  (reconectar el TPS a la BD + añadir módulos nuevos), con los mockups y POJOs por módulo.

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