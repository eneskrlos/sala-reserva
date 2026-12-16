-- =====================================================================
-- V4 — Bloqueo de usuarios (gestión de usuarios)
-- =====================================================================
-- Un usuario puede ser bloqueado manualmente por un ADMIN o de forma
-- automática tras superar el máximo de intentos de login fallidos.
-- Un usuario con activo = FALSE no puede autenticarse (login => 403).
-- Los usuarios existentes (incluida la semilla 'admin') quedan activos.

ALTER TABLE usuarios
    ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
