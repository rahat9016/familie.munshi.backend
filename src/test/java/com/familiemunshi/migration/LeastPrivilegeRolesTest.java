package com.familiemunshi.migration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * ops/db/least_privilege_roles.sql (audit M7) on PostgreSQL 16, for a fresh
 * database and for an existing one whose objects belong to the superuser.
 */
@Testcontainers
class LeastPrivilegeRolesTest {

    private static final String MIGRATOR_PASSWORD = "test-migrator-" + UUID.randomUUID();
    private static final String APP_PASSWORD = "test-app-" + UUID.randomUUID();

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @BeforeAll
    static void copyScript() {
        POSTGRES.copyFileToContainer(MountableFile.forHostPath("ops/db/least_privilege_roles.sql"), "/tmp/roles.sql");
    }

    @Test
    void freshDatabaseMigratedByMigratorAndUsedByApp() throws Exception {
        String db = "lp_fresh";
        createDatabase(db);
        runRoleScript(db);

        migrate(db, "fm_migrator", MIGRATOR_PASSWORD);

        assertAppIsLeastPrivileged(db);
        assertThat(as(db, POSTGRES.getUsername(), POSTGRES.getPassword()).queryForObject(
                "SELECT pg_get_userbyid(relowner) FROM pg_class WHERE relname = 'branches'", String.class))
                .isEqualTo("fm_migrator");
    }

    @Test
    void existingDatabaseOwnedBySuperuserIsHandedOver() throws Exception {
        String db = "lp_existing";
        createDatabase(db);
        migrate(db, POSTGRES.getUsername(), POSTGRES.getPassword());

        runRoleScript(db);
        runRoleScript(db); // re-running is safe

        JdbcTemplate admin = as(db, POSTGRES.getUsername(), POSTGRES.getPassword());
        assertThat(admin.queryForObject("""
                SELECT count(*) FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE n.nspname = 'public' AND c.relkind IN ('r', 'S', 'v', 'm')
                  AND pg_get_userbyid(c.relowner) <> 'fm_migrator'
                """, Integer.class)).as("objects not owned by fm_migrator").isZero();

        // A later migration (as fm_migrator) can alter existing tables and is again readable by the app.
        JdbcTemplate migrator = as(db, "fm_migrator", MIGRATOR_PASSWORD);
        migrator.execute("CREATE TABLE lp_probe (id uuid PRIMARY KEY)");
        migrator.execute("ALTER TABLE branches ADD COLUMN lp_probe_col int");
        migrate(db, "fm_migrator", MIGRATOR_PASSWORD);

        assertAppIsLeastPrivileged(db);
        as(db, "fm_app", APP_PASSWORD).update("INSERT INTO lp_probe (id) VALUES (?)", UUID.randomUUID());
    }

    private static void assertAppIsLeastPrivileged(String db) {
        JdbcTemplate app = as(db, "fm_app", APP_PASSWORD);

        UUID branch = UUID.randomUUID();
        app.update("INSERT INTO branches (id, code, name, is_active, created_at, updated_at) "
                + "VALUES (?, ?, ?, true, now(), now())", branch, "LP" + branch.toString().substring(0, 6), "LP " + branch);
        app.update("UPDATE branches SET name = name WHERE id = ?", branch);
        assertThat(app.queryForObject("SELECT count(*) FROM branches WHERE id = ?", Integer.class, branch)).isEqualTo(1);
        app.update("INSERT INTO audit_log (method, path, resource, status) VALUES ('POST', '/x', 'x', 200)");
        app.update("DELETE FROM branches WHERE id = ?", branch);
        assertThat(app.queryForObject("SELECT count(*) FROM flyway_schema_history", Integer.class)).isPositive();

        assertThat(app.queryForObject("SELECT rolsuper OR rolcreaterole OR rolcreatedb FROM pg_roles "
                + "WHERE rolname = current_user", Boolean.class)).isFalse();

        denied(app, "CREATE TABLE app_probe (id int)");
        denied(app, "DROP TABLE branches");
        denied(app, "ALTER TABLE branches ADD COLUMN x int");
        denied(app, "TRUNCATE audit_log");
        denied(app, "DELETE FROM flyway_schema_history");
        denied(app, "UPDATE flyway_schema_history SET success = false");
    }

    private static void denied(JdbcTemplate jdbc, String sql) {
        // 42501 insufficient_privilege ("permission denied", "must be owner")
        assertThatThrownBy(() -> jdbc.execute(sql)).as(sql).isInstanceOf(DataAccessException.class)
                .satisfies(e -> assertThat(((java.sql.SQLException) ((DataAccessException) e).getMostSpecificCause())
                        .getSQLState()).as(sql).isEqualTo("42501"));
    }

    private static void runRoleScript(String db) throws Exception {
        ExecResult r = POSTGRES.execInContainer("psql", "-U", POSTGRES.getUsername(), "-d", db,
                "-v", "ON_ERROR_STOP=1", "-v", "migrator_password=" + MIGRATOR_PASSWORD,
                "-v", "app_password=" + APP_PASSWORD, "-f", "/tmp/roles.sql");
        assertThat(r.getExitCode()).as("role script failed: %s", r.getStderr()).isZero();
    }

    private static void createDatabase(String db) {
        as("test", POSTGRES.getUsername(), POSTGRES.getPassword()).execute("CREATE DATABASE " + db);
    }

    private static void migrate(String db, String user, String password) {
        Flyway.configure().dataSource(url(db), user, password).locations("classpath:db/migration").load().migrate();
    }

    private static JdbcTemplate as(String db, String user, String password) {
        return new JdbcTemplate(new DriverManagerDataSource(url(db), user, password));
    }

    private static String url(String db) {
        return POSTGRES.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + db + "$1");
    }
}
