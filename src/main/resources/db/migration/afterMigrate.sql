-- Flyway callback, runs after every migrate (not versioned).
-- When the least-privilege roles exist (ops/db/least_privilege_roles.sql), the
-- application role may read but never rewrite the migration history. A fresh
-- database creates flyway_schema_history after the role script ran, and the
-- default privileges would otherwise give fm_app write access to it.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'fm_app')
       AND to_regclass('public.flyway_schema_history') IS NOT NULL THEN
        REVOKE INSERT, UPDATE, DELETE ON public.flyway_schema_history FROM fm_app;
    END IF;
END $$;
