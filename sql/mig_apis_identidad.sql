-- Migración: parámetros del autocompletado por DNI (RENIEC) y RUC (SUNAT).
-- Aplica sobre una BD ya poblada (el esquema.sql nuevo ya los trae). Idempotente:
-- ON CONFLICT no pisa un token ya configurado.
--
-- Uso:
--   docker exec -i galax_erp_db psql -U galax -d galax_erp < sql/mig_apis_identidad.sql
--
-- Para activar el autocompletado, pega tu token del proveedor (APIs Perú, etc.):
--   UPDATE parametro SET valor = 'TU_TOKEN_AQUI' WHERE clave = 'api_identidad_token';

INSERT INTO parametro (clave, valor, descripcion) VALUES
    ('api_dni_url', 'https://dniruc.apisperu.com/api/v1/dni/',
     'URL base del servicio de consulta de DNI (RENIEC). Se le anexa el número y el token.'),
    ('api_ruc_url', 'https://dniruc.apisperu.com/api/v1/ruc/',
     'URL base del servicio de consulta de RUC (SUNAT). Se le anexa el número y el token.'),
    ('api_identidad_token', '',
     'Token del proveedor de APIs (RENIEC/SUNAT). Vacío = autocompletado deshabilitado.')
ON CONFLICT (clave) DO NOTHING;
