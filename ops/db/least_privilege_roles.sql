-- Least-privilege database roles for Familie Munshi (database audit M7).
--
--   fm_migrator  owns the schema objects and runs Flyway (DDL). Used only by
--                the deployment / migration step.
--   fm_app       what the running application connects as: SELECT, INSERT,
--                UPDATE, DELETE on tables and USAGE on sequences. No DDL, no
--                TRUNCATE, no superuser, cannot change flyway_schema_history.
--
-- Run once per database as a superuser (re-running is safe). Pass passwords as
-- psql variables, never write them into this file:
--
--   psql "postgresql://<admin>@<host>:<port>/<db>" \
--        -v ON_ERROR_STOP=1 \
--        -v migrator_password="$FM_MIGRATOR_PASSWORD" \
--        -v app_password="$FM_APP_PASSWORD" \
--        -f ops/db/least_privilege_roles.sql
--
-- Works for a fresh database and for an existing one whose tables are owned by
-- postgres: ownership of every object in schema public moves to fm_migrator,
-- so later migrations can ALTER them. Take a backup (pg_dump) before running it
-- on an existing database. Never run it against production without an approved
-- change window.

\set ON_ERROR_STOP on

BEGIN;

-- Roles ---------------------------------------------------------------------
SELECT format('CREATE ROLE fm_migrator LOGIN PASSWORD %L', :'migrator_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'fm_migrator') \gexec
SELECT format('CREATE ROLE fm_app LOGIN PASSWORD %L', :'app_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'fm_app') \gexec

SELECT format('ALTER ROLE fm_migrator WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS PASSWORD %L',
              :'migrator_password') \gexec
SELECT format('ALTER ROLE fm_app WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS PASSWORD %L',
              :'app_password') \gexec

-- Database ------------------------------------------------------------------
-- TEMPORARY: some migrations use temporary lookup tables (V44).
SELECT format('GRANT CONNECT, TEMPORARY ON DATABASE %I TO fm_migrator', current_database()) \gexec
SELECT format('GRANT CONNECT ON DATABASE %I TO fm_app', current_database()) \gexec

-- Schema --------------------------------------------------------------------
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO fm_migrator;
GRANT USAGE ON SCHEMA public TO fm_app;

-- Existing objects move to fm_migrator (identity / serial sequences follow
-- their table automatically).
DO $$
DECLARE
    r record;
BEGIN
    FOR r IN
        SELECT c.oid::regclass AS obj,
               CASE c.relkind WHEN 'S' THEN 'SEQUENCE' WHEN 'v' THEN 'VIEW'
                              WHEN 'm' THEN 'MATERIALIZED VIEW' ELSE 'TABLE' END AS kind
        FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public'
          AND c.relkind IN ('r', 'p', 'v', 'm', 'S')
          AND pg_get_userbyid(c.relowner) <> 'fm_migrator'
          AND NOT EXISTS (SELECT 1 FROM pg_depend d
                          WHERE d.classid = 'pg_class'::regclass AND d.objid = c.oid AND d.deptype IN ('a', 'i'))
    LOOP
        EXECUTE format('ALTER %s %s OWNER TO fm_migrator', r.kind, r.obj);
    END LOOP;

    FOR r IN
        SELECT p.oid::regprocedure AS obj, CASE p.prokind WHEN 'p' THEN 'PROCEDURE' ELSE 'FUNCTION' END AS kind
        FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace
        WHERE n.nspname = 'public' AND pg_get_userbyid(p.proowner) <> 'fm_migrator'
          AND NOT EXISTS (SELECT 1 FROM pg_depend d WHERE d.objid = p.oid AND d.deptype = 'e')
    LOOP
        EXECUTE format('ALTER %s %s OWNER TO fm_migrator', r.kind, r.obj);
    END LOOP;
END $$;

-- Application privileges: existing objects ...
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO fm_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO fm_app;
REVOKE TRUNCATE, REFERENCES, TRIGGER ON ALL TABLES IN SCHEMA public FROM fm_app;

-- ... and everything fm_migrator creates later.
ALTER DEFAULT PRIVILEGES FOR ROLE fm_migrator IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO fm_app;
ALTER DEFAULT PRIVILEGES FOR ROLE fm_migrator IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO fm_app;

-- The application may read, never rewrite, the migration history
-- (db/migration/afterMigrate.sql repeats this after every migrate).
DO $$
BEGIN
    IF to_regclass('public.flyway_schema_history') IS NOT NULL THEN
        REVOKE INSERT, UPDATE, DELETE ON public.flyway_schema_history FROM fm_app;
    END IF;
END $$;

COMMIT;
