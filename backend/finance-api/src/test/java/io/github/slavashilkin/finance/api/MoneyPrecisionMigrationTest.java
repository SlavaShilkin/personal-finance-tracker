package io.github.slavashilkin.finance.api;

import java.math.BigDecimal;
import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@TestPropertySource(locations = "file:../../.env")
class MoneyPrecisionMigrationTest {

    @Autowired
    DataSource dataSource;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void postgresPreservesValidDecimalsAndRejectsExcessScaleOrMagnitude() {
        String schema = "db03_" + UUID.randomUUID().toString().replace("-", "");
        Flyway.configure()
                .dataSource(dataSource)
                .defaultSchema(schema)
                .locations("classpath:db/migration")
                .load()
                .migrate();

        try {
            UUID userId = UUID.randomUUID();
            UUID accountId = UUID.randomUUID();
            UUID openingId = UUID.randomUUID();
            UUID transferId = UUID.randomUUID();
            jdbcTemplate.update("INSERT INTO " + schema
                    + ".users (id, issuer, subject, email, timezone)"
                    + " VALUES (?, 'test', 'money', 'synthetic@example.test', 'UTC')", userId);
            jdbcTemplate.update("INSERT INTO " + schema
                    + ".accounts (id, user_id, name, type, currency)"
                    + " VALUES (?, ?, 'Test', 'CASH', 'EUR')", accountId, userId);
            jdbcTemplate.update("INSERT INTO " + schema
                    + ".transactions (id, user_id, type, status, transaction_date)"
                    + " VALUES (?, ?, 'OPENING_BALANCE', 'POSTED', DATE '2026-01-01')", openingId, userId);
            jdbcTemplate.update("INSERT INTO " + schema
                    + ".transactions (id, user_id, type, status, transaction_date)"
                    + " VALUES (?, ?, 'TRANSFER', 'POSTED', DATE '2026-01-01')", transferId, userId);

            UUID entryId = UUID.randomUUID();
            insertEntry(schema, entryId, userId, openingId, accountId, "0.01");
            assertEquals(new BigDecimal("0.01"), jdbcTemplate.queryForObject(
                    "SELECT signed_amount FROM " + schema + ".ledger_entries WHERE id = ?",
                    BigDecimal.class, entryId));
            assertThrows(DataIntegrityViolationException.class,
                    () -> insertEntry(schema, UUID.randomUUID(), userId, openingId, accountId, "1.230"));
            assertThrows(DataIntegrityViolationException.class,
                    () -> insertEntry(schema, UUID.randomUUID(), userId, openingId, accountId,
                            "100000000000000000.00"));

            assertThrows(DataIntegrityViolationException.class, () -> insertTransferDetails(
                    schema, transferId, "1.230", "1.00", "1.5"));
            assertThrows(DataIntegrityViolationException.class, () -> insertTransferDetails(
                    schema, transferId, "1.00", "1.00", "1.1234567890123"));
            insertTransferDetails(schema, transferId, "1.00", "1.00", "1.123456789012");
            assertEquals(new BigDecimal("1.123456789012"), jdbcTemplate.queryForObject(
                    "SELECT exchange_rate FROM " + schema + ".transfer_details WHERE transaction_id = ?",
                    BigDecimal.class, transferId));
        } finally {
            jdbcTemplate.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    private void insertEntry(String schema, UUID entryId, UUID userId, UUID transactionId,
                             UUID accountId, String amount) {
        jdbcTemplate.update("INSERT INTO " + schema
                + ".ledger_entries (id, user_id, transaction_id, account_id, signed_amount, currency)"
                + " VALUES (?, ?, ?, ?, ?, 'EUR')",
                entryId, userId, transactionId, accountId, new BigDecimal(amount));
    }

    private void insertTransferDetails(String schema, UUID transactionId,
                                       String sourceAmount, String destinationAmount, String rate) {
        jdbcTemplate.update("INSERT INTO " + schema
                + ".transfer_details (transaction_id, source_amount, destination_amount, exchange_rate)"
                + " VALUES (?, ?, ?, ?)",
                transactionId, new BigDecimal(sourceAmount), new BigDecimal(destinationAmount),
                new BigDecimal(rate));
    }
}
