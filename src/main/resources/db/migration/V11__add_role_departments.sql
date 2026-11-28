-- =====================================================================
-- V11: role department scoping
-- all_departments = true  -> role permissions apply in every department.
-- all_departments = false -> only departments in role_departments.
-- =====================================================================

ALTER TABLE roles
    ADD COLUMN IF NOT EXISTS all_departments boolean NOT NULL DEFAULT true;

CREATE TABLE IF NOT EXISTS role_departments (
    role_id        uuid NOT NULL,
    department_id  uuid NOT NULL,
    CONSTRAINT role_departments_pkey PRIMARY KEY (role_id, department_id),
    CONSTRAINT fk_role_departments_role FOREIGN KEY (role_id)
        REFERENCES roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_role_departments_department FOREIGN KEY (department_id)
        REFERENCES departments (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_role_departments_department ON role_departments (department_id);
