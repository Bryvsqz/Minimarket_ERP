--
-- PostgreSQL database dump
--

-- Dumped from database version 15.3 (Debian 15.3-1.pgdg120+1)
-- Dumped by pg_dump version 15.3 (Debian 15.3-1.pgdg120+1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Data for Name: usuario; Type: TABLE DATA; Schema: public; Owner: galax
--

SET SESSION AUTHORIZATION DEFAULT;

ALTER TABLE public.usuario DISABLE TRIGGER ALL;

COPY public.usuario (id_usuario, usuario, password_hash, rol, estado, fecha_creacion, id_admin_creador) FROM stdin;
1	admin	6da8a89950f7701d55565262b045a69554e4ecda4a84d4e138e04d895d89e1ab	ADMINISTRADOR	ACTIVO	2026-05-19 12:15:05	\N
2	cajero01	c0ed48365073df1323ea0f452f499cdffbeed456e3a90fce63a897e7f8ac97e8	CAJERO	ACTIVO	2026-05-19 12:15:05	1
3	Elias	b722cd454b7d23d05bc2e72daca502e2394a787f4799c7ff47ac72090506cf4b	ADMINISTRADOR	ACTIVO	2026-05-19 16:03:16	1
4	Bryan	13433927e87c54b7eeb576702a734a4c5a1aa997d3a11d553c295a305e608edb	ADMINISTRADOR	ACTIVO	2026-05-19 16:04:52	3
5	Denisse	bcba955d6fb4254b56fbc5c43644cbaf23ac9908437e50f239a6f745243cff64	CAJERO	ACTIVO	2026-05-19 18:51:28	1
7	gerente_test	45198cc0d124d26b83b7d637c27a02898a64d8e6617d04b8b8091cbaef4fcd09	GERENTE	ACTIVO	2026-06-26 23:47:59.137171	1
\.


ALTER TABLE public.usuario ENABLE TRIGGER ALL;

--
-- Data for Name: empleado; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.empleado DISABLE TRIGGER ALL;

COPY public.empleado (id_empleado, dni, nombres, apellidos, cargo, tipo_contrato, fecha_ingreso, remuneracion_base, estado, id_usuario) FROM stdin;
2	18832323	Julio	Castillo	Cajero	PLAZO_FIJO	2026-07-04	1100.00	ACTIVO	\N
1	74136656	Bryan	Vasquez	Cajero	PLAZO_FIJO	2026-07-04	1100.00	ACTIVO	\N
\.


ALTER TABLE public.empleado ENABLE TRIGGER ALL;

--
-- Data for Name: asistencia; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.asistencia DISABLE TRIGGER ALL;

COPY public.asistencia (id_asistencia, id_empleado, fecha, hora_entrada, hora_salida, estado) FROM stdin;
1	2	2026-07-04	08:00:00	17:00:00	PRESENTE
\.


ALTER TABLE public.asistencia ENABLE TRIGGER ALL;

--
-- Data for Name: producto; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.producto DISABLE TRIGGER ALL;

COPY public.producto (id_producto, codigo_barras, nombre, id_categoria, precio_venta, costo_promedio, stock, stock_minimo, es_perecible, estado) FROM stdin;
8	7750182033333	Atún en aceite 170g	1	6.50	4.8000	14	6	f	ACTIVO
12	MIGRADO-12	Cifrut	8	0.01	0.8000	0	0	f	INACTIVO
4	7750182003456	Papas Lays 43g	2	2.00	1.2000	36	10	f	ACTIVO
9	7750182012345	Chisitos UPAO	2	1.00	0.8000	38	5	f	ACTIVO
5	7750182007890	Galletas Oreo	2	2.50	2.0000	21	30	f	ACTIVO
15	7750100000025	Yogurt Gloria 1L	5	6.00	4.5000	13	3	t	ACTIVO
10	0000000000001	Inka Chips 120g	2	8.00	5.0000	4	10	f	ACTIVO
7	7750182022222	Aceite Vegetal 1L	1	8.90	7.2000	32	8	f	ACTIVO
2	7750182005678	Coca-Cola 500ml	3	2.80	1.9000	25	10	f	ACTIVO
6	7750182011111	Arroz Superior 1kg	1	5.20	4.1000	44	10	t	ACTIVO
14	7750100000018	Leche Gloria tarro	5	4.20	3.0000	345	5	t	ACTIVO
11	0000000000002	Cerveza Corona	4	7.00	5.5000	6	6	f	ACTIVO
1	7750182001234	Inca Kola 500ml	3	3.00	2.0000	40	12	f	ACTIVO
3	7750182009012	Agua San Luis 625ml	3	1.50	1.0000	1	12	f	ACTIVO
\.


ALTER TABLE public.producto ENABLE TRIGGER ALL;

--
-- Data for Name: lote; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.lote DISABLE TRIGGER ALL;

COPY public.lote (id_lote, id_producto, numero_lote, fecha_vencimiento, stock_lote, costo_unitario, fecha_ingreso, estado) FROM stdin;
2	14	L-2026-0620	2026-06-20	0	3.0000	2026-06-29	AGOTADO
3	15	L-2026-0610	2026-06-20	0	4.5000	2026-06-29	AGOTADO
7	14	L-0001	2026-10-03	334	3.0000	2026-07-03	ACTIVO
8	14	123123123	2026-10-10	1	3.0000	2026-07-03	ACTIVO
9	14	1212	2026-12-12	1	3.0000	2026-07-03	ACTIVO
1	14	L-2026-0915	2026-09-15	9	3.0000	2026-06-29	ACTIVO
10	15	L-2026-001	2026-07-20	1	4.5000	2026-07-04	ACTIVO
11	15	L-2026-002	2026-07-20	5	4.5000	2026-07-04	ACTIVO
12	15	L-2026-003	2026-07-21	7	4.5000	2026-07-04	ACTIVO
\.


ALTER TABLE public.lote ENABLE TRIGGER ALL;

--
-- Data for Name: baja_inventario; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.baja_inventario DISABLE TRIGGER ALL;

COPY public.baja_inventario (id_baja, id_producto, id_lote, nombre_producto, cantidad, motivo, costo_unitario, id_responsable, nombre_responsable, fecha_hora) FROM stdin;
1	14	2	Leche Gloria tarro	1	VENCIDO	3.0000	1	admin	2026-07-01 18:10:44.249926
2	14	2	Leche Gloria tarro	7	VENCIDO	3.0000	1	admin	2026-07-01 18:11:03.909224
3	15	3	Yogurt Gloria 1L	8	VENCIDO	4.5000	1	admin	2026-07-01 18:16:21.902322
4	14	1	Leche Gloria tarro	1	VENCIDO	3.0000	1	admin	2026-07-03 21:33:13.302734
5	14	1	Leche Gloria tarro	1	VENCIDO	3.0000	1	admin	2026-07-03 21:33:32.477474
\.


ALTER TABLE public.baja_inventario ENABLE TRIGGER ALL;

--
-- Data for Name: cliente; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.cliente DISABLE TRIGGER ALL;

COPY public.cliente (id_cliente, dni, nombres_apellidos, fecha_registro, saldo_puntos, segmento) FROM stdin;
1	26467234	Julio Pérez	2026-05-20 00:36:25	10	NUEVO
5	47100004	Ethan Hawke	2026-05-20 00:59:47	2	NUEVO
7	47100006	José José	2026-05-20 01:47:10	2	NUEVO
8	47100007	George Orwell	2026-05-20 21:01:34	13	NUEVO
10	47100009	Haruki Murakami	2026-05-29 22:14:58	7	NUEVO
9	47100008	Jim Morrison	2026-05-20 21:18:56	34	NUEVO
3	47100002	Jimmy Page	2026-05-20 00:44:21	117	RECURRENTE
6	47100005	Julie Delpy	2026-05-20 01:01:05	8	RECURRENTE
4	47100003	Brad Pitt	2026-05-20 00:52:33	36	NUEVO
11	47100010	Chris Cornell	2026-06-29 11:44:01.430171	14	NUEVO
2	47100001	Leonardo DiCaprio	2026-05-20 00:42:24	72	NUEVO
\.


ALTER TABLE public.cliente ENABLE TRIGGER ALL;

--
-- Data for Name: proveedor; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.proveedor DISABLE TRIGGER ALL;

COPY public.proveedor (id_proveedor, ruc, razon_social, contacto, telefono, condicion_pago, estado) FROM stdin;
6	12345678910	Alvarez Bohl	Franco Gutierrez	997475365	CONTADO	ACTIVO
7	12345678911	Laive	Luis Smith	999493652	CREDITO	ACTIVO
\.


ALTER TABLE public.proveedor ENABLE TRIGGER ALL;

--
-- Data for Name: orden_compra; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.orden_compra DISABLE TRIGGER ALL;

COPY public.orden_compra (id_orden, id_proveedor, fecha_emision, total, estado, id_usuario_crea, id_gerente_aprueba, fecha_aprobacion, observacion) FROM stdin;
9	6	2026-07-03 16:33:54.182992	1002.00	RECIBIDA_TOTAL	1	7	2026-07-03 16:36:52.041479	\N
10	6	2026-07-03 16:35:52.821025	3.00	RECIBIDA_TOTAL	1	1	2026-07-03 16:41:55.80976	Aprobación automática (total dentro del umbral)
11	6	2026-07-03 16:46:02.130859	3.00	RECIBIDA_TOTAL	1	1	2026-07-03 16:46:02.173243	Aprobación automática (total dentro del umbral)
15	6	2026-07-03 21:50:12.353639	35.50	RECIBIDA_TOTAL	1	1	2026-07-03 21:50:12.391453	Aprobación automática (total dentro del umbral)
17	7	2026-07-03 21:51:32.471127	3.80	RECIBIDA_TOTAL	1	1	2026-07-03 21:51:32.506006	Aprobación automática (total dentro del umbral)
16	7	2026-07-03 21:50:39.461003	72.00	RECIBIDA_TOTAL	1	1	2026-07-03 21:50:39.502785	Aprobación automática (total dentro del umbral)
14	6	2026-07-03 21:47:56.477903	8.00	RECIBIDA_TOTAL	1	1	2026-07-03 21:47:56.517328	Aprobación automática (total dentro del umbral)
13	7	2026-07-03 17:04:56.69019	4.50	RECIBIDA_TOTAL	1	1	2026-07-03 17:04:56.753983	Aprobación automática (total dentro del umbral)
12	6	2026-07-03 16:47:27.796867	74.00	RECIBIDA_TOTAL	1	1	2026-07-03 16:47:27.871167	Aprobación automática (total dentro del umbral)
18	6	2026-07-04 16:00:42.429604	7.20	RECIBIDA_TOTAL	1	1	2026-07-04 16:00:42.475143	Aprobación automática (total dentro del umbral)
\.


ALTER TABLE public.orden_compra ENABLE TRIGGER ALL;

--
-- Data for Name: recepcion; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.recepcion DISABLE TRIGGER ALL;

COPY public.recepcion (id_recepcion, id_orden, fecha_hora, id_usuario, observacion) FROM stdin;
8	9	2026-07-03 16:40:55.632857	1	\N
9	10	2026-07-03 16:44:34.281103	1	\N
10	11	2026-07-03 17:05:23.285118	1	\N
11	15	2026-07-03 21:50:49.663228	1	\N
12	17	2026-07-03 21:53:32.316816	1	\N
13	16	2026-07-03 21:55:06.769803	1	\N
14	16	2026-07-03 21:55:28.673966	1	\N
15	14	2026-07-04 15:27:44.252173	1	\N
16	14	2026-07-04 15:27:59.720115	1	\N
17	13	2026-07-04 15:28:48.382673	1	\N
18	12	2026-07-04 15:29:53.010672	1	\N
19	12	2026-07-04 15:30:53.732306	1	\N
20	18	2026-07-04 16:00:50.435983	1	\N
\.


ALTER TABLE public.recepcion ENABLE TRIGGER ALL;

--
-- Data for Name: cuenta_por_pagar; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.cuenta_por_pagar DISABLE TRIGGER ALL;

COPY public.cuenta_por_pagar (id_cxp, id_orden, id_recepcion, monto, saldo, fecha_emision, fecha_vencimiento, estado) FROM stdin;
6	17	12	3.80	0.00	2026-07-03	2026-08-02	PAGADA
7	16	14	72.00	0.00	2026-07-03	2026-08-02	PAGADA
8	9	8	1002.00	0.00	2026-07-03	2026-07-03	PAGADA
9	10	9	3.00	0.00	2026-07-03	2026-07-03	PAGADA
10	11	10	3.00	0.00	2026-07-03	2026-07-03	PAGADA
11	15	11	35.50	0.00	2026-07-03	2026-07-03	PAGADA
12	14	15	4.00	0.00	2026-07-04	2026-07-04	PAGADA
13	14	16	4.00	0.00	2026-07-04	2026-07-04	PAGADA
14	13	17	4.50	0.00	2026-07-04	2026-08-03	PAGADA
15	12	18	42.50	0.00	2026-07-04	2026-07-04	PAGADA
16	12	19	31.50	0.00	2026-07-04	2026-07-04	PAGADA
17	18	20	7.20	0.00	2026-07-04	2026-07-04	PAGADA
\.


ALTER TABLE public.cuenta_por_pagar ENABLE TRIGGER ALL;

--
-- Data for Name: evaluacion; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.evaluacion DISABLE TRIGGER ALL;

COPY public.evaluacion (id_evaluacion, id_empleado, periodo, puntaje, comentarios, estado, id_evaluador, id_gerente_aprueba, fecha_registro, fecha_aprobacion) FROM stdin;
1	2	2026-S2	4.14	\N	APROBADA	1	7	2026-07-04 15:41:18.140736	2026-07-04 15:54:49.674214
2	1	2026-S2	3.00	\N	DEVUELTA	1	\N	2026-07-04 17:55:45.142967	\N
\.


ALTER TABLE public.evaluacion ENABLE TRIGGER ALL;

--
-- Data for Name: detalle_evaluacion; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.detalle_evaluacion DISABLE TRIGGER ALL;

COPY public.detalle_evaluacion (id_detalle_eval, id_evaluacion, criterio, puntaje) FROM stdin;
1	1	PUNTUALIDAD	5
2	1	ATENCION_CLIENTE	3
3	1	TRABAJO_EN_EQUIPO	4
4	1	PRODUCTIVIDAD	4
5	1	INICIATIVA	3
6	1	PRESENTACION	5
7	1	EXACTITUD_CAJA	5
8	2	PUNTUALIDAD_ASISTENCIA	3
9	2	ATENCION_CLIENTE	3
10	2	TRABAJO_EQUIPO_ACTITUD	3
11	2	RESPONSABILIDAD_NORMAS	3
12	2	HONESTIDAD_INTEGRIDAD	3
13	2	MANEJO_INVENTARIO_ORDEN	3
14	2	EXACTITUD_CAJA	3
\.


ALTER TABLE public.detalle_evaluacion ENABLE TRIGGER ALL;

--
-- Data for Name: detalle_orden_compra; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.detalle_orden_compra DISABLE TRIGGER ALL;

COPY public.detalle_orden_compra (id_detalle, id_orden, id_producto, cantidad, costo_unitario, cantidad_recibida) FROM stdin;
10	9	14	334	3.0000	334
12	10	14	1	3.0000	1
13	11	14	1	3.0000	1
18	15	9	10	0.8000	10
19	15	11	5	5.5000	5
21	17	1	1	2.0000	1
22	17	9	1	0.8000	1
23	17	3	1	1.0000	1
20	16	7	10	7.2000	10
17	14	9	10	0.8000	10
16	13	15	1	4.5000	1
14	12	5	10	2.0000	10
15	12	15	12	4.5000	12
24	18	7	1	7.2000	1
\.


ALTER TABLE public.detalle_orden_compra ENABLE TRIGGER ALL;

--
-- Data for Name: planilla; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.planilla DISABLE TRIGGER ALL;

COPY public.planilla (id_planilla, periodo, fecha_generacion, total_neto, estado, id_usuario) FROM stdin;
2	2026-07	2026-07-04 15:44:37.312236	42.31	PAGADA	1
\.


ALTER TABLE public.planilla ENABLE TRIGGER ALL;

--
-- Data for Name: detalle_planilla; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.detalle_planilla DISABLE TRIGGER ALL;

COPY public.detalle_planilla (id_detalle_planilla, id_planilla, id_empleado, sueldo_base, dias_asistidos, descuentos, adicionales, neto) FROM stdin;
1	2	2	1100.00	1	0.00	0.00	42.31
2	2	1	1100.00	0	0.00	0.00	0.00
\.


ALTER TABLE public.detalle_planilla ENABLE TRIGGER ALL;

--
-- Data for Name: detalle_recepcion; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.detalle_recepcion DISABLE TRIGGER ALL;

COPY public.detalle_recepcion (id_detalle_recep, id_recepcion, id_producto, id_lote, cantidad_recibida, costo_unitario) FROM stdin;
8	8	14	7	334	3.0000
9	9	14	8	1	3.0000
10	10	14	9	1	3.0000
11	11	9	\N	10	0.8000
12	11	11	\N	5	5.5000
13	12	1	\N	1	2.0000
14	12	9	\N	1	0.8000
15	12	3	\N	1	1.0000
16	13	7	\N	5	7.2000
17	14	7	\N	5	7.2000
18	15	9	\N	5	0.8000
19	16	9	\N	5	0.8000
20	17	15	10	1	4.5000
21	18	5	\N	10	2.0000
22	18	15	11	5	4.5000
23	19	15	12	7	4.5000
24	20	7	\N	1	7.2000
\.


ALTER TABLE public.detalle_recepcion ENABLE TRIGGER ALL;

--
-- Data for Name: turno; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.turno DISABLE TRIGGER ALL;

COPY public.turno (id_turno, fecha_apertura, fecha_cierre, id_usuario_apertura, id_usuario_cierre, total_efectivo_calc, total_digital_calc, total_efectivo_contado, diferencia, num_ventas, estado, observaciones) FROM stdin;
1	2026-05-19 12:25:20	2026-05-19 19:01:22	2	1	25.10	72.00	25.10	0.00	9	CERRADO	Ninguna
2	2026-05-19 19:02:45	2026-05-20 01:07:03	2	1	166.40	103.00	156.40	-10.00	7	CON_DIFERENCIA	El administrador tomó 10 soles prestados
3	2026-05-20 01:47:16	2026-05-20 02:08:09	2	1	2.50	0.00	2.50	0.00	1	CERRADO	\N
4	2026-05-20 11:09:41	2026-05-21 17:49:20	2	1	65.00	2.00	60.00	-5.00	6	CON_DIFERENCIA	\N
5	2026-05-21 18:36:50	2026-05-21 18:39:29	2	3	2.80	0.00	5.00	2.20	1	CON_DIFERENCIA	\N
6	2026-05-29 22:15:03	2026-05-29 22:20:01	2	1	0.00	0.00	0.00	0.00	1	CERRADO	\N
7	2026-06-27 13:55:37.913829	2026-06-29 17:09:40.875875	2	2	46.60	5.60	46.60	0.00	11	CERRADO	
8	2026-06-29 17:09:52.368032	2026-06-29 17:09:58.680641	2	2	8.90	0.00	10.00	1.10	1	CON_DIFERENCIA	
10	2026-06-30 12:02:03.450395	2026-06-30 13:05:52.988861	2	2	8.80	-0.50	8.80	0.00	3	CERRADO	
11	2026-06-30 13:06:11.194659	2026-06-30 13:06:36.64739	2	2	8.90	0.00	10.00	1.10	1	CON_DIFERENCIA	
12	2026-06-30 23:44:26.239856	\N	2	\N	0.00	0.00	\N	\N	0	ABIERTO	\N
\.


ALTER TABLE public.turno ENABLE TRIGGER ALL;

--
-- Data for Name: venta; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.venta DISABLE TRIGGER ALL;

COPY public.venta (id_venta, fecha_hora, id_cajero, id_turno, id_cliente, metodo_pago, total, estado) FROM stdin;
1	2026-05-19 12:23:32	2	1	\N	EFECTIVO	4.00	COBRADA
2	2026-05-19 16:54:38	2	1	\N	YAPE	43.50	COBRADA
3	2026-05-19 17:03:56	2	1	\N	EFECTIVO	2.00	COBRADA
4	2026-05-19 17:04:29	2	1	\N	EFECTIVO	14.10	COBRADA
5	2026-05-19 17:05:21	2	1	\N	EFECTIVO	3.00	COBRADA
6	2026-05-19 17:18:09	2	1	\N	EFECTIVO	2.00	COBRADA
7	2026-05-19 18:51:51	5	1	\N	YAPE	3.00	COBRADA
8	2026-05-19 18:52:35	5	1	\N	YAPE	1.50	COBRADA
9	2026-05-19 18:58:41	5	1	\N	YAPE	24.00	COBRADA
10	2026-05-19 19:02:38	2	2	\N	YAPE	3.00	COBRADA
11	2026-05-20 00:34:58	5	2	1	EFECTIVO	10.80	COBRADA
12	2026-05-20 00:39:01	5	2	2	YAPE	100.00	COBRADA
13	2026-05-20 00:42:29	5	2	3	EFECTIVO	113.40	COBRADA
14	2026-05-20 00:51:13	2	2	4	EFECTIVO	36.40	COBRADA
15	2026-05-20 00:56:37	2	2	5	EFECTIVO	2.80	COBRADA
16	2026-05-20 01:00:39	2	2	6	EFECTIVO	3.00	COBRADA
17	2026-05-20 01:45:52	2	3	7	EFECTIVO	2.50	COBRADA
18	2026-05-20 11:07:20	2	4	6	EFECTIVO	3.00	COBRADA
19	2026-05-20 11:09:49	2	4	6	PLIN	2.00	COBRADA
20	2026-05-20 18:08:46	2	4	3	EFECTIVO	2.50	COBRADA
21	2026-05-20 21:00:06	2	4	8	EFECTIVO	13.50	COBRADA
22	2026-05-20 21:17:41	5	4	9	EFECTIVO	34.00	COBRADA
23	2026-05-20 23:35:56	2	4	2	EFECTIVO	12.00	COBRADA
24	2026-05-21 18:33:40	2	5	3	EFECTIVO	2.80	COBRADA
25	2026-05-29 22:13:15	2	6	10	EFECTIVO	7.20	COBRADA
27	2026-06-27 13:52:51.098756	2	7	\N	EFECTIVO	4.00	COBRADA
28	2026-06-27 13:55:47.800677	2	7	\N	YAPE	2.80	COBRADA
29	2026-06-27 14:12:09.88357	2	7	\N	EFECTIVO	2.80	COBRADA
30	2026-06-27 14:13:19.147271	2	7	\N	EFECTIVO	7.48	COBRADA
31	2026-06-29 11:31:58.581237	2	7	11	EFECTIVO	12.90	COBRADA
32	2026-06-29 11:44:42.643573	2	7	\N	YAPE	2.80	COBRADA
33	2026-06-29 11:45:01.041042	2	7	11	EFECTIVO	2.80	COBRADA
34	2026-06-29 12:12:37.459779	2	7	\N	EFECTIVO	2.52	COBRADA
35	2026-06-29 16:59:02.725322	2	7	2	EFECTIVO	5.20	COBRADA
36	2026-06-29 17:06:12.415376	2	7	\N	EFECTIVO	8.90	COBRADA
37	2026-06-29 17:07:48.776672	2	7	\N	EFECTIVO	1.00	COBRADA
38	2026-06-29 17:08:05.468144	2	8	\N	EFECTIVO	8.90	COBRADA
40	2026-06-30 11:58:31.843785	2	10	2	YAPE	3.70	COBRADA
41	2026-06-30 12:02:27.347786	2	10	\N	EFECTIVO	7.00	COBRADA
42	2026-06-30 12:12:26.925672	2	10	\N	EFECTIVO	1.80	COBRADA
43	2026-06-30 13:05:30.066985	2	11	\N	EFECTIVO	8.90	COBRADA
44	2026-06-30 23:43:58.518622	2	12	2	EFECTIVO	2.25	COBRADA
\.


ALTER TABLE public.venta ENABLE TRIGGER ALL;

--
-- Data for Name: devolucion; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.devolucion DISABLE TRIGGER ALL;

COPY public.devolucion (id_devolucion, id_venta_original, correlativo_ticket, id_producto, nombre_producto, cantidad, monto_devolver, tipo_resolucion, motivo, id_admin, nombre_admin, fecha_hora) FROM stdin;
1	1	GLX-000001	1	Inca Kola 500ml	1	3.00	REEMBOLSO	\N	1	admin	2026-05-20 00:47:35
2	2	GLX-000002	5	Galletas Oreo	1	2.50	CAMBIO	\N	1	admin	2026-05-20 00:49:49
3	17	GLX-000017	5	Galletas Oreo	1	2.50	CAMBIO	\N	1	admin	2026-05-20 01:49:55
4	16	GLX-000016	1	Inca Kola 500ml	1	3.00	REEMBOLSO	\N	1	admin	2026-05-20 01:50:51
5	21	GLX-000021	3	Agua San Luis 625ml	9	13.50	CAMBIO	\N	1	admin	2026-05-20 21:03:40
6	14	GLX-000014	8	Atún en aceite 170g	4	26.00	REEMBOLSO	\N	1	admin	2026-05-20 21:15:55
7	14	GLX-000014	6	Arroz Superior 1kg	2	10.40	REEMBOLSO	\N	1	admin	2026-05-20 21:15:55
8	24	GLX-000024	2	Coca-Cola 500ml	2	5.60	REEMBOLSO	\N	3	Elias	2026-05-21 18:43:01
9	25	GLX-000025	10	Inka Chips 120g	1	7.20	REEMBOLSO	Producto vencido	1	admin	2026-05-29 22:18:16
10	35	GLX-000034	6	Arroz Superior 1kg	1	5.20	CAMBIO	\N	2	cajero01	2026-06-29 17:07:04.123836
11	37	GLX-000036	9	Chisitos UPAO	1	1.00	REEMBOLSO	Abierto	2	cajero01	2026-06-29 17:09:16.53093
12	40	GLX-000038	14	Leche Gloria tarro	1	4.20	REEMBOLSO	\N	2	cajero01	2026-06-30 12:03:22.288414
\.


ALTER TABLE public.devolucion ENABLE TRIGGER ALL;

--
-- Data for Name: gasto; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.gasto DISABLE TRIGGER ALL;

COPY public.gasto (id_gasto, categoria, monto, fecha, descripcion, id_usuario, fecha_registro) FROM stdin;
1	PERSONAL	3600.00	2026-07-03	\N	1	2026-07-03 17:00:02.431965
2	SERVICIOS	120.00	2026-07-03	Recibo de luz	1	2026-07-03 17:00:44.741101
4	PERSONAL	42.31	2026-07-04	Planilla 2026-07	1	2026-07-04 17:53:47.493301
\.


ALTER TABLE public.gasto ENABLE TRIGGER ALL;

--
-- Data for Name: historial_precio; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.historial_precio DISABLE TRIGGER ALL;

COPY public.historial_precio (id_historial, id_producto, nombre_producto, pv_anterior, pv_nuevo, pc_anterior, pc_nuevo, id_admin, nombre_admin, fecha_hora) FROM stdin;
\.


ALTER TABLE public.historial_precio ENABLE TRIGGER ALL;

--
-- Data for Name: promocion; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.promocion DISABLE TRIGGER ALL;

COPY public.promocion (id_promocion, nombre, tipo, id_categoria, cantidad_min, cantidad_paga, porcentaje, fecha_inicio, fecha_fin, estado) FROM stdin;
1	2x1 Gaseosas	COMBO	3	2	1	\N	2026-06-01	2026-12-31	VIGENTE
2	-10% Snacks	CATEGORIA	2	\N	\N	10.00	2026-06-01	2026-12-31	VIGENTE
\.


ALTER TABLE public.promocion ENABLE TRIGGER ALL;

--
-- Data for Name: item_venta; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.item_venta DISABLE TRIGGER ALL;

COPY public.item_venta (id_item, id_venta, id_producto, id_lote, nombre_producto, cantidad, precio_unitario, descuento, id_promocion) FROM stdin;
1	1	1	\N	Inca Kola 500ml	1	3.00	0.00	\N
2	1	9	\N	Chisitos UPAO	1	1.00	0.00	\N
3	2	10	\N	Inka Chips 120g	1	8.00	0.00	\N
4	2	11	\N	Cerveza Corona	4	7.00	0.00	\N
5	2	9	\N	Chisitos UPAO	2	1.00	0.00	\N
6	2	3	\N	Agua San Luis 625ml	2	1.50	0.00	\N
7	2	5	\N	Galletas Oreo	1	2.50	0.00	\N
8	3	9	\N	Chisitos UPAO	2	1.00	0.00	\N
9	4	6	\N	Arroz Superior 1kg	1	5.20	0.00	\N
10	4	7	\N	Aceite Vegetal 1L	1	8.90	0.00	\N
11	5	3	\N	Agua San Luis 625ml	2	1.50	0.00	\N
12	6	4	\N	Papas Lays 43g	1	2.00	0.00	\N
13	7	1	\N	Inca Kola 500ml	1	3.00	0.00	\N
14	8	3	\N	Agua San Luis 625ml	1	1.50	0.00	\N
15	9	10	\N	Inka Chips 120g	3	8.00	0.00	\N
16	10	1	\N	Inca Kola 500ml	1	3.00	0.00	\N
17	11	1	\N	Inca Kola 500ml	1	3.00	0.00	\N
18	11	2	\N	Coca-Cola 500ml	1	2.80	0.00	\N
19	11	9	\N	Chisitos UPAO	5	1.00	0.00	\N
20	12	11	\N	Cerveza Corona	12	7.00	0.00	\N
21	12	10	\N	Inka Chips 120g	2	8.00	0.00	\N
22	13	11	\N	Cerveza Corona	18	7.00	10.00	\N
23	14	8	\N	Atún en aceite 170g	4	6.50	0.00	\N
24	14	6	\N	Arroz Superior 1kg	2	5.20	0.00	\N
25	15	2	\N	Coca-Cola 500ml	1	2.80	0.00	\N
26	16	1	\N	Inca Kola 500ml	1	3.00	0.00	\N
27	17	5	\N	Galletas Oreo	1	2.50	0.00	\N
28	18	3	\N	Agua San Luis 625ml	2	1.50	0.00	\N
29	19	4	\N	Papas Lays 43g	1	2.00	0.00	\N
30	20	5	\N	Galletas Oreo	1	2.50	0.00	\N
31	21	3	\N	Agua San Luis 625ml	9	1.50	0.00	\N
32	22	5	\N	Galletas Oreo	16	2.50	15.00	\N
33	23	1	\N	Inca Kola 500ml	4	3.00	0.00	\N
34	24	2	\N	Coca-Cola 500ml	2	2.80	50.00	\N
35	25	10	\N	Inka Chips 120g	1	8.00	10.00	\N
36	27	4	\N	Papas Lays 43g	2	2.00	0.00	\N
37	28	2	\N	Coca-Cola 500ml	1	2.80	0.00	\N
38	29	2	\N	Coca-Cola 500ml	1	2.80	0.00	\N
39	30	2	\N	Coca-Cola 500ml	1	2.80	0.00	\N
40	30	6	\N	Arroz Superior 1kg	1	5.20	10.00	\N
41	31	2	\N	Coca-Cola 500ml	1	2.80	10.00	\N
42	31	5	\N	Galletas Oreo	1	2.50	5.00	\N
43	31	10	\N	Inka Chips 120g	1	8.00	0.00	\N
44	32	2	\N	Coca-Cola 500ml	1	2.80	0.00	\N
45	33	2	\N	Coca-Cola 500ml	1	2.80	0.00	\N
46	34	2	\N	Coca-Cola 500ml	1	2.80	10.00	\N
47	35	6	\N	Arroz Superior 1kg	1	5.20	0.00	\N
48	36	7	\N	Aceite Vegetal 1L	1	8.90	0.00	\N
49	37	9	\N	Chisitos UPAO	1	1.00	0.00	\N
50	38	7	\N	Aceite Vegetal 1L	1	8.90	0.00	\N
53	40	14	1	Leche Gloria tarro	1	4.20	0.00	\N
54	41	11	\N	Cerveza Corona	1	7.00	0.00	\N
55	42	9	\N	Chisitos UPAO	2	1.00	10.00	2
56	43	7	\N	Aceite Vegetal 1L	1	8.90	0.00	\N
57	44	5	\N	Galletas Oreo	1	2.50	10.00	2
\.


ALTER TABLE public.item_venta ENABLE TRIGGER ALL;

--
-- Data for Name: meta_venta; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.meta_venta DISABLE TRIGGER ALL;

COPY public.meta_venta (id_meta, periodo, alcance, id_categoria, id_cajero, monto_objetivo, id_gerente, fecha_registro) FROM stdin;
1	2026-07	GLOBAL	\N	\N	3000.00	7	2026-06-30 12:22:49.68155
2	2026-06	GLOBAL	\N	\N	1000.00	7	2026-06-30 12:24:04.164375
\.


ALTER TABLE public.meta_venta ENABLE TRIGGER ALL;

--
-- Data for Name: movimiento_puntos; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.movimiento_puntos DISABLE TRIGGER ALL;

COPY public.movimiento_puntos (id_mov_puntos, id_cliente, tipo, puntos, equivalente_soles, id_venta, fecha_hora) FROM stdin;
1	1	ACUMULA	10	0.00	11	2026-05-20 00:34:58
2	2	ACUMULA	100	0.00	12	2026-05-20 00:39:01
3	3	ACUMULA	113	0.00	13	2026-05-20 00:42:29
4	4	ACUMULA	36	0.00	14	2026-05-20 00:51:13
5	5	ACUMULA	2	0.00	15	2026-05-20 00:56:37
6	6	ACUMULA	3	0.00	16	2026-05-20 01:00:39
7	7	ACUMULA	2	0.00	17	2026-05-20 01:45:52
8	6	ACUMULA	3	0.00	18	2026-05-20 11:07:20
9	6	ACUMULA	2	0.00	19	2026-05-20 11:09:49
10	3	ACUMULA	2	0.00	20	2026-05-20 18:08:46
11	8	ACUMULA	13	0.00	21	2026-05-20 21:00:06
12	9	ACUMULA	34	0.00	22	2026-05-20 21:17:41
13	2	ACUMULA	12	0.00	23	2026-05-20 23:35:56
14	3	ACUMULA	2	0.00	24	2026-05-21 18:33:40
15	10	ACUMULA	7	0.00	25	2026-05-29 22:13:15
16	11	ACUMULA	12	0.00	31	2026-06-29 11:31:58.581237
17	11	ACUMULA	2	0.00	33	2026-06-29 11:45:01.041042
18	2	ACUMULA	5	0.00	35	2026-06-29 16:59:02.725322
19	2	CANJE	50	0.50	40	2026-06-30 12:02:03.609772
20	2	ACUMULA	3	0.00	40	2026-06-30 12:02:03.622423
21	2	ACUMULA	2	0.00	44	2026-06-30 23:44:26.369911
\.


ALTER TABLE public.movimiento_puntos ENABLE TRIGGER ALL;

--
-- Data for Name: movimiento_stock; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.movimiento_stock DISABLE TRIGGER ALL;

COPY public.movimiento_stock (id_movimiento, id_producto, nombre_producto, tipo, stock_anterior, stock_nuevo, precio_compra_unit, id_usuario, nombre_usuario, fecha_hora, referencia) FROM stdin;
1	9	Chisitos UPAO	INGRESO	0	100	0.8000	1	admin	2026-05-19 12:20:36	Alta de producto
2	5	Galletas Oreo	AJUSTE_MANUAL	30	0	\N	1	admin	2026-05-19 16:20:24	Edición manual
3	5	Galletas Oreo	AJUSTE_MANUAL	0	34	\N	1	admin	2026-05-19 16:36:27	Edición manual
4	10	a	INGRESO	0	1	1.0000	1	admin	2026-05-19 16:40:36	Alta de producto
5	10	a	AJUSTE_MANUAL	1	0	\N	1	admin	2026-05-19 16:40:49	Baja del producto
6	10	Inka Chips 120g	INGRESO	0	10	5.0000	1	admin	2026-05-19 16:43:10	Alta de producto
7	10	Inka Chips 120g	AJUSTE_MANUAL	10	12	\N	1	admin	2026-05-19 16:45:21	Edición manual
8	11	Cerveza Corona	INGRESO	0	36	5.5000	1	admin	2026-05-19 16:48:04	Alta de producto
9	1	Inca Kola 500ml	DEVOLUCION	44	44	\N	1	admin	2026-05-20 00:47:35	Reembolso ticket GLX-000001 (producto defectuoso retenido)
10	5	Galletas Oreo	VENTA	33	32	\N	1	admin	2026-05-20 00:49:49	Cambio por devolución ticket GLX-000002
11	5	Galletas Oreo	VENTA	32	31	\N	2	cajero01	2026-05-20 01:47:16	Ticket GLX-000017
12	5	Galletas Oreo	VENTA	31	30	\N	1	admin	2026-05-20 01:49:55	Cambio por devolución ticket GLX-000017
13	1	Inca Kola 500ml	DEVOLUCION	43	43	\N	1	admin	2026-05-20 01:50:51	Reembolso ticket GLX-000016 (producto defectuoso retenido)
14	3	Agua San Luis 625ml	VENTA	19	17	\N	2	cajero01	2026-05-20 11:09:41	Ticket GLX-000018
15	4	Papas Lays 43g	VENTA	39	38	\N	2	cajero01	2026-05-20 11:10:06	Ticket GLX-000019
16	5	Galletas Oreo	VENTA	30	29	\N	2	cajero01	2026-05-20 18:09:17	Ticket GLX-000020
17	3	Agua San Luis 625ml	VENTA	17	8	\N	2	cajero01	2026-05-20 21:01:39	Ticket GLX-000021
18	3	Agua San Luis 625ml	VENTA	8	0	\N	1	admin	2026-05-20 21:03:40	Cambio por devolución ticket GLX-000021
19	8	Atún en aceite 170g	DEVOLUCION	14	14	\N	1	admin	2026-05-20 21:15:55	Reembolso ticket GLX-000014 (producto defectuoso retenido)
20	6	Arroz Superior 1kg	DEVOLUCION	47	47	\N	1	admin	2026-05-20 21:15:55	Reembolso ticket GLX-000014 (producto defectuoso retenido)
21	5	Galletas Oreo	VENTA	29	13	\N	5	Denisse	2026-05-20 21:19:00	Ticket GLX-000022
22	1	Inca Kola 500ml	VENTA	43	39	\N	2	cajero01	2026-05-20 23:36:17	Ticket GLX-000023
23	12	Cifrut	INGRESO	0	20	0.8000	1	admin	2026-05-21 17:44:48	Alta de producto
24	12	Cifrut	AJUSTE_MANUAL	20	0	\N	1	admin	2026-05-21 17:45:42	Baja del producto
25	2	Coca-Cola 500ml	VENTA	34	32	\N	2	cajero01	2026-05-21 18:36:50	Ticket GLX-000024
26	9	Chisitos UPAO	AJUSTE_MANUAL	90	20	\N	3	Elias	2026-05-21 18:37:51	Edición manual
27	2	Coca-Cola 500ml	DEVOLUCION	32	32	\N	3	Elias	2026-05-21 18:43:01	Reembolso ticket GLX-000024 (producto defectuoso retenido)
28	10	Inka Chips 120g	VENTA	6	5	\N	2	cajero01	2026-05-29 22:15:03	Ticket GLX-000025
29	10	Inka Chips 120g	DEVOLUCION	5	5	\N	1	admin	2026-05-29 22:18:16	Reembolso ticket GLX-000025 (producto defectuoso retenido)
30	4	Papas Lays 43g	VENTA	38	36	\N	2	cajero01	2026-06-27 13:55:37.913829	Venta #27
31	2	Coca-Cola 500ml	VENTA	32	31	\N	2	cajero01	2026-06-27 14:01:29.933911	Venta #28
32	2	Coca-Cola 500ml	VENTA	31	30	\N	2	cajero01	2026-06-27 14:12:54.376887	Venta #29
33	2	Coca-Cola 500ml	VENTA	30	29	\N	2	cajero01	2026-06-27 14:14:54.04146	Venta #30
34	6	Arroz Superior 1kg	VENTA	47	46	\N	2	cajero01	2026-06-27 14:14:54.04146	Venta #30
35	2	Coca-Cola 500ml	VENTA	29	28	\N	2	cajero01	2026-06-29 11:44:33.356358	Venta #31
36	5	Galletas Oreo	VENTA	13	12	\N	2	cajero01	2026-06-29 11:44:33.356358	Venta #31
37	10	Inka Chips 120g	VENTA	5	4	\N	2	cajero01	2026-06-29 11:44:33.356358	Venta #31
38	2	Coca-Cola 500ml	VENTA	28	27	\N	2	cajero01	2026-06-29 11:45:01.021329	Venta #32
39	2	Coca-Cola 500ml	VENTA	27	26	\N	2	cajero01	2026-06-29 11:45:59.329064	Venta #33
40	2	Coca-Cola 500ml	VENTA	26	25	\N	2	cajero01	2026-06-29 12:13:23.60409	Venta #34
41	6	Arroz Superior 1kg	VENTA	46	45	\N	2	cajero01	2026-06-29 16:59:28.795985	Venta #35
42	6	Arroz Superior 1kg	VENTA	45	44	\N	2	cajero01	2026-06-29 17:07:04.123836	Cambio ticket GLX-000034
43	7	Aceite Vegetal 1L	VENTA	24	23	\N	2	cajero01	2026-06-29 17:07:47.031778	Venta #36
44	9	Chisitos UPAO	VENTA	20	19	\N	2	cajero01	2026-06-29 17:08:01.100785	Venta #37
45	9	Chisitos UPAO	DEVOLUCION	19	19	\N	2	cajero01	2026-06-29 17:09:16.53093	Reembolso ticket GLX-000036 (producto retenido)
46	7	Aceite Vegetal 1L	VENTA	23	22	\N	2	cajero01	2026-06-29 17:09:52.368032	Venta #38
48	14	Leche Gloria tarro	VENTA	20	19	\N	2	cajero01	2026-06-30 12:02:03.450395	Venta #40
49	14	Leche Gloria tarro	DEVOLUCION	19	19	\N	2	cajero01	2026-06-30 12:03:22.288414	Reembolso ticket GLX-000038 (producto retenido)
50	11	Cerveza Corona	VENTA	2	1	\N	2	cajero01	2026-06-30 12:04:00.279308	Venta #41
51	9	Chisitos UPAO	VENTA	19	17	\N	2	cajero01	2026-06-30 12:13:38.266506	Venta #42
52	7	Aceite Vegetal 1L	VENTA	22	21	\N	2	cajero01	2026-06-30 13:06:11.194659	Venta #43
53	5	Galletas Oreo	VENTA	12	11	\N	2	cajero01	2026-06-30 23:44:26.239856	Venta #44
54	14	Leche Gloria tarro	BAJA	19	18	\N	1	admin	2026-07-01 18:10:44.249926	BAJA-VENCIDO
55	14	Leche Gloria tarro	BAJA	18	11	\N	1	admin	2026-07-01 18:11:03.909224	BAJA-VENCIDO
56	15	Yogurt Gloria 1L	BAJA	8	0	\N	1	admin	2026-07-01 18:16:21.902322	BAJA-VENCIDO
67	14	Leche Gloria tarro	INGRESO	11	345	3.0000	1	admin	2026-07-03 16:40:55.632857	OC-9
68	14	Leche Gloria tarro	INGRESO	345	346	3.0000	1	admin	2026-07-03 16:44:34.281103	OC-10
69	14	Leche Gloria tarro	INGRESO	346	347	3.0000	1	admin	2026-07-03 17:05:23.285118	OC-11
70	14	Leche Gloria tarro	BAJA	347	346	\N	1	admin	2026-07-03 21:33:13.302734	BAJA-VENCIDO
71	14	Leche Gloria tarro	BAJA	346	345	\N	1	admin	2026-07-03 21:33:32.477474	BAJA-VENCIDO
72	9	Chisitos UPAO	INGRESO	17	27	0.8000	1	admin	2026-07-03 21:50:49.663228	OC-15
73	11	Cerveza Corona	INGRESO	1	6	5.5000	1	admin	2026-07-03 21:50:49.663228	OC-15
74	1	Inca Kola 500ml	INGRESO	39	40	2.0000	1	admin	2026-07-03 21:53:32.316816	OC-17
75	9	Chisitos UPAO	INGRESO	27	28	0.8000	1	admin	2026-07-03 21:53:32.316816	OC-17
76	3	Agua San Luis 625ml	INGRESO	0	1	1.0000	1	admin	2026-07-03 21:53:32.316816	OC-17
77	7	Aceite Vegetal 1L	INGRESO	21	26	7.2000	1	admin	2026-07-03 21:55:06.769803	OC-16
78	7	Aceite Vegetal 1L	INGRESO	26	31	7.2000	1	admin	2026-07-03 21:55:28.673966	OC-16
79	9	Chisitos UPAO	INGRESO	28	33	0.8000	1	admin	2026-07-04 15:27:44.252173	OC-14
80	9	Chisitos UPAO	INGRESO	33	38	0.8000	1	admin	2026-07-04 15:27:59.720115	OC-14
81	15	Yogurt Gloria 1L	INGRESO	0	1	4.5000	1	admin	2026-07-04 15:28:48.382673	OC-13
82	5	Galletas Oreo	INGRESO	11	21	2.0000	1	admin	2026-07-04 15:29:53.010672	OC-12
83	15	Yogurt Gloria 1L	INGRESO	1	6	4.5000	1	admin	2026-07-04 15:29:53.010672	OC-12
84	15	Yogurt Gloria 1L	INGRESO	6	13	4.5000	1	admin	2026-07-04 15:30:53.732306	OC-12
85	7	Aceite Vegetal 1L	INGRESO	31	32	7.2000	1	admin	2026-07-04 16:00:50.435983	OC-18
\.


ALTER TABLE public.movimiento_stock ENABLE TRIGGER ALL;

--
-- Data for Name: pago; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.pago DISABLE TRIGGER ALL;

COPY public.pago (id_pago, id_cxp, monto, metodo, fecha, id_usuario) FROM stdin;
2	6	3.80	EFECTIVO	2026-07-03	1
3	7	72.00	TRANSFERENCIA	2026-07-03	1
4	8	1002.00	EFECTIVO	2026-07-03	1
5	9	3.00	EFECTIVO	2026-07-03	1
6	10	3.00	EFECTIVO	2026-07-03	1
7	11	35.50	EFECTIVO	2026-07-03	1
8	12	4.00	EFECTIVO	2026-07-04	1
9	13	4.00	EFECTIVO	2026-07-04	1
10	14	4.50	TRANSFERENCIA	2026-07-04	1
11	15	42.50	EFECTIVO	2026-07-04	1
12	16	31.50	EFECTIVO	2026-07-04	1
13	17	7.20	EFECTIVO	2026-07-04	1
\.


ALTER TABLE public.pago ENABLE TRIGGER ALL;

--
-- Data for Name: presupuesto; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.presupuesto DISABLE TRIGGER ALL;

COPY public.presupuesto (id_presupuesto, periodo, categoria, monto, id_gerente) FROM stdin;
1	2026-07	SERVICIOS	300.00	7
2	2026-07	PERSONAL	4000.00	7
\.


ALTER TABLE public.presupuesto ENABLE TRIGGER ALL;

--
-- Data for Name: producto_proveedor; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.producto_proveedor DISABLE TRIGGER ALL;

COPY public.producto_proveedor (id_producto, id_proveedor, precio_costo_ref) FROM stdin;
14	6	3.0000
\.


ALTER TABLE public.producto_proveedor ENABLE TRIGGER ALL;

--
-- Data for Name: ticket; Type: TABLE DATA; Schema: public; Owner: galax
--

ALTER TABLE public.ticket DISABLE TRIGGER ALL;

COPY public.ticket (id_ticket, correlativo, id_venta, fecha_hora, total_cobrado, monto_pagado, vuelto, impreso) FROM stdin;
1	GLX-000001	1	2026-05-19 12:25:20	4.00	4.00	0.00	t
2	GLX-000002	2	2026-05-19 17:03:54	43.50	43.50	0.00	t
3	GLX-000003	3	2026-05-19 17:04:28	2.00	2.00	0.00	t
4	GLX-000004	4	2026-05-19 17:05:20	14.10	20.00	5.90	t
5	GLX-000005	5	2026-05-19 17:06:20	3.00	5.00	2.00	t
6	GLX-000006	6	2026-05-19 17:18:55	2.00	2.00	0.00	t
7	GLX-000007	7	2026-05-19 18:52:32	3.00	3.00	0.00	t
8	GLX-000008	8	2026-05-19 18:52:48	1.50	1.50	0.00	t
9	GLX-000009	9	2026-05-19 18:58:56	24.00	24.00	0.00	t
10	GLX-000010	10	2026-05-19 19:02:45	3.00	3.00	0.00	t
11	GLX-000011	11	2026-05-20 00:36:31	10.80	12.00	1.20	t
12	GLX-000012	12	2026-05-20 00:42:28	100.00	100.00	0.00	t
13	GLX-000013	13	2026-05-20 00:44:26	113.40	200.00	86.60	t
14	GLX-000014	14	2026-05-20 00:52:36	36.40	50.00	13.60	t
15	GLX-000015	15	2026-05-20 00:59:49	2.80	5.00	2.20	t
16	GLX-000016	16	2026-05-20 01:01:07	3.00	3.00	0.00	t
17	GLX-000017	17	2026-05-20 01:47:16	2.50	2.50	0.00	t
18	GLX-000018	18	2026-05-20 11:09:41	3.00	5.00	2.00	t
19	GLX-000019	19	2026-05-20 11:10:06	2.00	2.00	0.00	t
20	GLX-000020	20	2026-05-20 18:09:17	2.50	3.00	0.50	t
21	GLX-000021	21	2026-05-20 21:01:39	13.50	20.00	6.50	t
22	GLX-000022	22	2026-05-20 21:19:00	34.00	100.00	66.00	t
23	GLX-000023	23	2026-05-20 23:36:17	12.00	12.00	0.00	t
24	GLX-000024	24	2026-05-21 18:36:50	2.80	3.00	0.20	t
25	GLX-000025	25	2026-05-29 22:15:03	7.20	10.00	2.80	t
26	GLX-000026	27	2026-06-27 13:55:37.949743	4.00	10.00	6.00	t
27	GLX-000027	28	2026-06-27 14:01:29.944089	2.80	2.80	0.00	t
28	GLX-000028	29	2026-06-27 14:12:54.388663	2.80	3.00	0.20	t
29	GLX-000029	30	2026-06-27 14:14:54.052465	7.48	10.00	2.52	t
30	GLX-000030	31	2026-06-29 11:44:33.411126	12.90	20.00	7.10	t
31	GLX-000031	32	2026-06-29 11:45:01.030645	2.80	2.80	0.00	t
32	GLX-000032	33	2026-06-29 11:45:59.338647	2.80	3.00	0.20	t
33	GLX-000033	34	2026-06-29 12:13:23.62401	2.52	5.00	2.48	t
34	GLX-000034	35	2026-06-29 16:59:28.813576	5.20	7.00	1.80	t
35	GLX-000035	36	2026-06-29 17:07:47.051618	8.90	10.00	1.10	t
36	GLX-000036	37	2026-06-29 17:08:01.108339	1.00	1.00	0.00	t
37	GLX-000037	38	2026-06-29 17:09:52.381514	8.90	10.00	1.10	t
39	GLX-000038	40	2026-06-30 12:02:03.595806	3.70	3.70	0.00	t
40	GLX-000040	41	2026-06-30 12:04:00.310628	7.00	7.00	0.00	t
41	GLX-000041	42	2026-06-30 12:13:38.290259	1.80	5.00	3.20	t
42	GLX-000042	43	2026-06-30 13:06:11.211058	8.90	10.00	1.10	t
43	GLX-000043	44	2026-06-30 23:44:26.353403	2.25	3.00	0.75	t
\.


ALTER TABLE public.ticket ENABLE TRIGGER ALL;

--
-- Name: asistencia_id_asistencia_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.asistencia_id_asistencia_seq', 1, true);


--
-- Name: baja_inventario_id_baja_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.baja_inventario_id_baja_seq', 5, true);


--
-- Name: categoria_id_categoria_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.categoria_id_categoria_seq', 8, true);


--
-- Name: cliente_id_cliente_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.cliente_id_cliente_seq', 11, true);


--
-- Name: cuenta_por_pagar_id_cxp_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.cuenta_por_pagar_id_cxp_seq', 17, true);


--
-- Name: detalle_evaluacion_id_detalle_eval_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.detalle_evaluacion_id_detalle_eval_seq', 14, true);


--
-- Name: detalle_orden_compra_id_detalle_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.detalle_orden_compra_id_detalle_seq', 24, true);


--
-- Name: detalle_planilla_id_detalle_planilla_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.detalle_planilla_id_detalle_planilla_seq', 2, true);


--
-- Name: detalle_recepcion_id_detalle_recep_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.detalle_recepcion_id_detalle_recep_seq', 24, true);


--
-- Name: devolucion_id_devolucion_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.devolucion_id_devolucion_seq', 12, true);


--
-- Name: empleado_id_empleado_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.empleado_id_empleado_seq', 2, true);


--
-- Name: evaluacion_id_evaluacion_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.evaluacion_id_evaluacion_seq', 2, true);


--
-- Name: gasto_id_gasto_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.gasto_id_gasto_seq', 4, true);


--
-- Name: historial_precio_id_historial_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.historial_precio_id_historial_seq', 1, false);


--
-- Name: item_venta_id_item_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.item_venta_id_item_seq', 57, true);


--
-- Name: lote_id_lote_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.lote_id_lote_seq', 12, true);


--
-- Name: meta_venta_id_meta_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.meta_venta_id_meta_seq', 2, true);


--
-- Name: movimiento_puntos_id_mov_puntos_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.movimiento_puntos_id_mov_puntos_seq', 21, true);


--
-- Name: movimiento_stock_id_movimiento_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.movimiento_stock_id_movimiento_seq', 85, true);


--
-- Name: orden_compra_id_orden_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.orden_compra_id_orden_seq', 18, true);


--
-- Name: pago_id_pago_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.pago_id_pago_seq', 13, true);


--
-- Name: planilla_id_planilla_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.planilla_id_planilla_seq', 2, true);


--
-- Name: presupuesto_id_presupuesto_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.presupuesto_id_presupuesto_seq', 2, true);


--
-- Name: producto_id_producto_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.producto_id_producto_seq', 19, true);


--
-- Name: promocion_id_promocion_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.promocion_id_promocion_seq', 2, true);


--
-- Name: proveedor_id_proveedor_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.proveedor_id_proveedor_seq', 7, true);


--
-- Name: recepcion_id_recepcion_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.recepcion_id_recepcion_seq', 20, true);


--
-- Name: segmento_id_segmento_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.segmento_id_segmento_seq', 3, true);


--
-- Name: ticket_id_ticket_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.ticket_id_ticket_seq', 43, true);


--
-- Name: turno_id_turno_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.turno_id_turno_seq', 12, true);


--
-- Name: usuario_id_usuario_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.usuario_id_usuario_seq', 7, true);


--
-- Name: venta_id_venta_seq; Type: SEQUENCE SET; Schema: public; Owner: galax
--

SELECT pg_catalog.setval('public.venta_id_venta_seq', 44, true);


--
-- PostgreSQL database dump complete
--

