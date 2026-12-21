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
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@TestPropertySource(locations = "file:../../.env")
class LedgerDatabaseTransactionTest {

    @Autowired
    DataSource dataSource;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void invalidSecondTransferEntryRollsBackHeaderDetailsAndFirstEntry() {
        String schema = newSchema();
        try {
            UUID owner = user(schema);
            UUID source = account(schema, owner, "EUR");
            UUID destination = account(schema, owner, "USD");
            UUID transfer = UUID.randomUUID();
            TransactionTemplate transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));

            assertThrows(DataIntegrityViolationException.class, () -> transaction.executeWithoutResult(status -> {
                insertTransaction(schema, transfer, owner, "TRANSFER", null);
                jdbcTemplate.update("INSERT INTO " + schema
                        + ".transfer_details (transaction_id, source_amount, destination_amount, exchange_rate)"
                        + " VALUES (?, 10.50, 11.00, 1.047619047619)", transfer);
                insertEntry(schema, owner, transfer, source, "-10.50", "EUR");
                insertEntry(schema, owner, transfer, destination, "11.00", "EUR");
            }));

            assertThat(count(schema, "transactions", "id", transfer)).isZero();
            assertThat(count(schema, "transfer_details", "transaction_id", transfer)).isZero();
            assertThat(count(schema, "ledger_entries", "transaction_id", transfer)).isZero();
            assertThat(balance(schema, owner, source)).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(balance(schema, owner, destination)).isEqualByComparingTo(BigDecimal.ZERO);
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void signedEntrySumIncludesTransferAndExactCompensatingReversal() {
        String schema = newSchema();
        try {
            UUID owner = user(schema);
            UUID source = account(schema, owner, "EUR");
            UUID destination = account(schema, owner, "EUR");
            UUID opening = UUID.randomUUID();
            UUID transfer = UUID.randomUUID();
            UUID reversal = UUID.randomUUID();

            insertTransaction(schema, opening, owner, "OPENING_BALANCE", null);
            insertEntry(schema, owner, opening, source, "100.00", "EUR");
            insertTransaction(schema, transfer, owner, "TRANSFER", null);
            insertEntry(schema, owner, transfer, source, "-12.34", "EUR");
            insertEntry(schema, owner, transfer, destination, "12.34", "EUR");
            insertTransaction(schema, reversal, owner, "REVERSAL", transfer);
            insertEntry(schema, owner, reversal, source, "12.34", "EUR");
            insertEntry(schema, owner, reversal, destination, "-12.34", "EUR");

            assertThat(balance(schema, owner, source)).isEqualByComparingTo("100.00");
            assertThat(balance(schema, owner, destination)).isEqualByComparingTo("0.00");
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + schema + ".ledger_entries",
                    Integer.class)).isEqualTo(5);
        } finally {
            dropSchema(schema);
        }
    }

    private String newSchema() {
        String schema = "db04_" + UUID.randomUUID().toString().replace("-", "");
        Flyway.configure()
                .dataSource(dataSource)
                .defaultSchema(schema)
                .locations("classpath:db/migration")
                .load()
                .migrate();
        return schema;
    }

    private void dropSchema(String schema) {
        jdbcTemplate.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
    }

    private UUID user(String schema) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO " + schema
                + ".users (id, issuer, subject, email, timezone)"
                + " VALUES (?, 'test', ?, 'synthetic@example.test', 'UTC')", id, id.toString());
        return id;
    }

    private UUID account(String schema, UUID userId, String currency) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO " + schema
                + ".accounts (id, user_id, name, type, currency) VALUES (?, ?, 'Test', 'CASH', ?)",
                id, userId, currency);
        return id;
    }

    private void insertTransaction(String schema, UUID id, UUID userId, String type, UUID reversesId) {
        jdbcTemplate.update("INSERT INTO " + schema
                + ".transactions (id, user_id, type, status, transaction_date, reverses_id)"
                + " VALUES (?, ?, ?, 'POSTED', DATE '2026-01-01', ?)",
                id, userId, type, reversesId);
    }

    private void insertEntry(String schema, UUID userId, UUID transactionId,
                             UUID accountId, String amount, String currency) {
        jdbcTemplate.update("INSERT INTO " + schema
                + ".ledger_entries (id, user_id, transaction_id, account_id, signed_amount, currency)"
                + " VALUES (?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), userId, transactionId, accountId, new BigDecimal(amount), currency);
    }

    private int count(String schema, String table, String column, UUID id) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + schema + "." + table + " WHERE " + column + " = ?",
                Integer.class, id);
    }

    private BigDecimal balance(String schema, UUID userId, UUID accountId) {
        return jdbcTemplate.queryForObject("SELECT COALESCE(SUM(signed_amount), 0) FROM " + schema
                + ".ledger_entries WHERE user_id = ? AND account_id = ?",
                BigDecimal.class, userId, accountId);
    }
}
