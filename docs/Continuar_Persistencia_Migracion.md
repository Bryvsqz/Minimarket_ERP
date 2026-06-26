# Continuación — Fase A: capa de persistencia + migración de datos

> Prompt auto-contenido para abrir una sesión nueva y limpia de Claude Code.
> Copia el bloque de abajo como primer mensaje (o di: "lee este archivo y sigue").

---

Continúo el proyecto **ERP Galax** (curso Sistemas Empresariales, UPAO). Actúa como
Senior Software Architect y dev full-stack; explica decisiones y comenta en español
la lógica compleja. Antes de un cambio amplio, propón un plan corto y espera mi visto bueno.

## Estado actual (al 2026-06-25)

- **TPS terminado** (Java Swing, MVC, **sin Maven/Gradle**). Persiste en archivos `.txt`
  (CSV) en `/data` vía `FileManager`. Es la línea base **aceptada: NO modificar sin
  indicación**; sus simplificaciones son deliberadas, no defectos.
- **BD del ERP (PostgreSQL 15.3 en Docker): diseñada, implementada y VALIDADA en vivo.**
  34 tablas + 1 vista, cubre los **20 RF** (5 Must + 9 Should + 6 Could). Artefactos
  sincronizados: `sql/esquema.sql`, `sql/galax_erp.dbml`, `docs/Modelo_Datos_ERP.md`.
  Conexión: contenedor `galax_erp_db`, db `galax_erp`, user `galax` / pass `galax123`,
  host **`localhost:5433`**. (Levantar: `docker compose up -d`. Ver `docs/Levantar_BD_Docker.md`.)
- **Interfaces:** 43 mockups HTML en `docs/mockups/` (espejo 1:1 para Swing) + `index.html`.
  Diseño cerrado.
- **Código ERP Java: AÚN NO ESCRITO. La BD todavía NO está conectada al TPS.**

## Orden de trabajo acordado (3 fases)

- **Fase A — ESTA SESIÓN:** entidades del dominio + capa de persistencia (JDBC) +
  migración de datos `.txt → BD`.
- **Fase B:** implementar **todas** las vistas Swing como **cascarón navegable** —
  construidas sobre las entidades del dominio y con *controllers* stub, **sin lógica de
  negocio todavía** (los 43 mockups son el espejo). Condición para no rehacer nada:
  las vistas usan los POJOs reales (no datos hardcodeados sueltos) y los enganches de
  lógica quedan como métodos `TODO`.
- **Fase C:** cablear la lógica (DAO → controller → vista) **módulo por módulo**, con
  datos reales; rellenar los stubs sin reescribir las pantallas.

## Objetivo de esta sesión (Fase A)

1. **Explorar primero** (no escribir código aún): `FileManager`, los DAO existentes en
   `galax-tps/src/galax/model/dao/`, las entidades en `.../model/entities/`, el formato
   real de los `/data/*.txt`, y cómo se compila/ejecuta el proyecto (sin Maven).
2. **Proponer un plan corto y esperar visto bueno.**
3. **Implementar:**
   - **a) Entidades/POJOs faltantes** (Proveedor, OrdenCompra + detalle, Empleado, Lote,
     y las de los RF Should/Could: promoción, movimiento de puntos, meta, baja, recepción,
     gasto, cuenta por pagar/pago, presupuesto, asistencia, planilla, evaluación), con
     **validaciones rigurosas en los setters**. Reutilizar las del TPS (Producto, Venta,
     Cliente, Usuario, ItemVenta, Ticket, Turno…).
   - **b) Infraestructura de persistencia:** `ConnectionManager` JDBC, un **DAO base**,
     manejo de **transacciones ACID** (imprescindible para cobro y recepción de compra),
     manejo de errores con try-catch. **Añadir el driver JDBC de PostgreSQL (`.jar`) al
     classpath manualmente** (no hay Maven/Gradle) y documentar el cómo (build/run).
   - **c) Migración `/data/*.txt → BD`:** cargar **maestros primero** (categoria, usuario,
     producto, cliente), luego transaccionales; **validar totales de control** (conteos y
     sumas) tras cada carga, y reportar diferencias.

## Reglas de oro (del CLAUDE.md)

- MVC estricto. Montos en **DECIMAL** (nunca double). Operaciones multi-tabla
  **transaccionales (ACID)**. Validaciones en setters. Login con **tokenización**
  (operaciones críticas validan token). No reintroducir como "mejoras" las
  simplificaciones del TPS. No modificar el TPS base sin indicación.

## Leer al entrar

`CLAUDE.md`, `docs/Modelo_Datos_ERP.md`, `sql/esquema.sql`, `docs/AS-IS_y_capacidades.md`,
`docs/Levantar_BD_Docker.md`, y la memoria del proyecto (db design, tps overview, alcance).
