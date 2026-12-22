package io.github.slavashilkin.finance.api;

import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(locations = "file:../../.env")
class FinanceApiApplicationTest {

    @Autowired
    DataSource dataSource;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void coreMigrationsRunOnceOnCleanSchema() {
        String schema = "pf06_" + UUID.randomUUID().toString().replace("-", "");
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .defaultSchema(schema)
                .locations("classpath:db/migration")
                .load();

        try {
            assertThat(flyway.migrate().migrationsExecuted).isEqualTo(4);
            assertThat(appliedMigrationCount(schema)).isEqualTo(4);
            assertThat(flyway.migrate().migrationsExecuted).isZero();
            assertThat(appliedMigrationCount(schema)).isEqualTo(4);
        } finally {
            jdbcTemplate.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    private int appliedMigrationCount(String schema) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + schema + ".flyway_schema_history WHERE version IN ('1', '2', '3', '4') AND success",
                Integer.class);
    }
}
