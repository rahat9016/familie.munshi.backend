package com.familiemunshi.migration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Upgrade path of the audit migrations (V38-V45): a database at V37 with
 * existing data is migrated to the latest version, backfills are checked, and
 * inconsistent data stops the migration without changing anything.
 */
@Testcontainers
class MigrationUpgradeTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @Test
    void upgradesExistingDataFromV37() {
        DataSource ds = database("upgrade_ok");
        migrate(ds, "37");
        JdbcTemplate jdbc = new JdbcTemplate(ds);

        UUID branch = UUID.randomUUID();
        UUID box = UUID.randomUUID();
        UUID move = UUID.randomUUID();
        UUID gone = UUID.randomUUID();
        jdbc.update("INSERT INTO branches (id, code, name, is_active, created_at, updated_at) "
                + "VALUES (?, 'B1', 'Branch 1', true, now(), now())", branch);
        jdbc.update("INSERT INTO branch_boxes (id, branch_id, code) VALUES (?, ?, 'BOX-1')", box, branch);
        jdbc.update("INSERT INTO stock_moves (id, box_id, branch_id, style_number, colorway, size, qty, reason) "
                + "VALUES (?, ?, ?, 'S1', 'C1', 'M', 3, 'PUT_IN')", move, box, branch);
        jdbc.update("INSERT INTO teamwear_orders (number, customer_id, email, customer, lines, target_date) VALUES "
                + "('T-EMPTY', NULL, 'a@example.test', '{}', '[]', ''), "
                + "('T-DATE', ?, 'b@example.test', '{}', '[]', '2027-03-01')", gone);
        jdbc.update("INSERT INTO suppliers (id, code, name, currency, created_at, updated_at) VALUES "
                + "(gen_random_uuid(), 'S1', 'One', 'US Dollar', now(), now()), "
                + "(gen_random_uuid(), 'S2', 'Two', ' eur ', now(), now()), "
                + "(gen_random_uuid(), 'S3', 'Three', '', now(), now()), "
                + "(gen_random_uuid(), 'S4', 'Four', NULL, now(), now())");

        migrate(ds, null);

        assertThat(jdbc.queryForObject("SELECT max(version::int) FROM flyway_schema_history WHERE success",
                Integer.class)).isGreaterThanOrEqualTo(45);
        assertThat(jdbc.queryForObject("SELECT box_code FROM stock_moves WHERE id = ?", String.class, move))
                .isEqualTo("BOX-1");

        Map<String, Object> empty = jdbc.queryForMap("SELECT target_date FROM teamwear_orders WHERE number = 'T-EMPTY'");
        assertThat(empty.get("target_date")).isNull();
        Map<String, Object> dated = jdbc.queryForMap(
                "SELECT target_date, customer_id FROM teamwear_orders WHERE number = 'T-DATE'");
        assertThat(((java.sql.Date) dated.get("target_date")).toLocalDate()).isEqualTo(LocalDate.of(2027, 3, 1));
        assertThat(dated.get("customer_id")).as("unknown customer id is cleared like ON DELETE SET NULL").isNull();

        assertThat(jdbc.queryForList("SELECT coalesce(currency, '-') FROM suppliers ORDER BY code", String.class))
                .containsExactly("USD", "EUR", "-", "-");
    }

    @Test
    void inconsistentDataStopsTheMigrationAndChangesNothing() {
        DataSource ds = database("upgrade_bad");
        migrate(ds, "37");
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        UUID branchA = UUID.randomUUID();
        UUID branchB = UUID.randomUUID();
        UUID box = UUID.randomUUID();
        jdbc.update("INSERT INTO branches (id, code, name, is_active, created_at, updated_at) VALUES "
                + "(?, 'BA', 'A', true, now(), now()), (?, 'BB', 'B', true, now(), now())", branchA, branchB);
        jdbc.update("INSERT INTO branch_boxes (id, branch_id, code) VALUES (?, ?, 'X')", box, branchA);
        jdbc.update("INSERT INTO stock_moves (id, box_id, branch_id, style_number, colorway, size, qty, reason) "
                + "VALUES (gen_random_uuid(), ?, ?, 'S1', 'C1', 'M', 1, 'PUT_IN')", box, branchB);

        assertThatThrownBy(() -> migrate(ds, null))
                .isInstanceOf(FlywayException.class)
                .hasMessageContaining("V38")
                .hasMessageContaining("another branch than their box");

        assertThat(jdbc.queryForObject("SELECT max(version::int) FROM flyway_schema_history WHERE success",
                Integer.class)).isEqualTo(37);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM information_schema.columns "
                + "WHERE table_name = 'stock_moves' AND column_name = 'box_code'", Integer.class)).isZero();
    }

    private static DataSource database(String name) {
        new JdbcTemplate(new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword())).execute("CREATE DATABASE " + name);
        String url = POSTGRES.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + name + "$1");
        return new DriverManagerDataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static void migrate(DataSource ds, String target) {
        var config = Flyway.configure().dataSource(ds).locations("classpath:db/migration");
        if (target != null) config.target(target);
        config.load().migrate();
    }
}
