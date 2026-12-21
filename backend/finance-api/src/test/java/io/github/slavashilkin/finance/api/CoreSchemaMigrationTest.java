package io.github.slavashilkin.finance.api;

import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@TestPropertySource(locations = "file:../../.env")
class CoreSchemaMigrationTest {

    @Autowired
    DataSource dataSource;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void foreignKeysKeepEntriesAndCategoriesWithinOneOwnerAndCurrency() {
        String schema = newSchema();
        try {
            UUID alice = user(schema, "alice");
            UUID bob = user(schema, "bob");
            UUID account = account(schema, alice, "EUR");
            UUID category = category(schema, alice, "Groceries");
            UUID bobTransaction = transaction(schema, bob, "OPENING_BALANCE", null, null);
            UUID aliceTransaction = transaction(schema, alice, "OPENING_BALANCE", null, null);

            assertThatThrownBy(() -> entry(schema, bob, bobTransaction, account, "EUR"))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> entry(schema, alice, aliceTransaction, account, "USD"))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> transaction(schema, bob, "EXPENSE", category, null))
                    .isInstanceOf(DataIntegrityViolationException.class);

            entry(schema, alice, aliceTransaction, account, "EUR");
            assertThatThrownBy(() -> jdbcTemplate.update(
                    "UPDATE " + schema + ".accounts SET currency = 'USD' WHERE id = ?", account))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbcTemplate.update(
                    "UPDATE " + schema + ".accounts SET user_id = ? WHERE id = ?", bob, account))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void uniquenessAndImmutabilityProtectPostedHistory() {
        String schema = newSchema();
        try {
            UUID owner = user(schema, "owner");
            UUID account = account(schema, owner, "EUR");
            assertThatThrownBy(() -> user(schema, "owner"))
                    .isInstanceOf(DataIntegrityViolationException.class);
            category(schema, owner, "Groceries");
            assertThatThrownBy(() -> category(schema, owner, "groceries"))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> account(schema, owner, "GBP"))
                    .isInstanceOf(DataIntegrityViolationException.class);

            UUID original = transaction(schema, owner, "OPENING_BALANCE", null, null);
            UUID entry = entry(schema, owner, original, account, "EUR");
            transaction(schema, owner, "REVERSAL", null, original);
            assertThatThrownBy(() -> transaction(schema, owner, "REVERSAL", null, original))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbcTemplate.update(
                    "UPDATE " + schema + ".ledger_entries SET signed_amount = 2 WHERE id = ?", entry))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbcTemplate.update(
                    "DELETE FROM " + schema + ".ledger_entries WHERE id = ?", entry))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbcTemplate.update(
                    "UPDATE " + schema + ".transactions SET description = 'changed' WHERE id = ?", original))
                    .isInstanceOf(DataIntegrityViolationException.class);

            UUID transfer = transaction(schema, owner, "TRANSFER", null, null);
            assertThatThrownBy(() -> jdbcTemplate.update("INSERT INTO " + schema
                    + ".transfer_details (transaction_id, source_amount, destination_amount)"
                    + " VALUES (?, -1, 1)", transfer))
                    .isInstanceOf(DataIntegrityViolationException.class);
            jdbcTemplate.update("INSERT INTO " + schema
                    + ".transfer_details (transaction_id, source_amount, destination_amount)"
                    + " VALUES (?, 1, 1)", transfer);
            assertThatThrownBy(() -> jdbcTemplate.update("UPDATE " + schema
                    + ".transfer_details SET source_amount = 2 WHERE transaction_id = ?", transfer))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            dropSchema(schema);
        }
    }

    private String newSchema() {
        String schema = "db02_" + UUID.randomUUID().toString().replace("-", "");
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

    private UUID user(String schema, String subject) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO " + schema
                + ".users (id, issuer, subject, email, timezone) VALUES (?, 'test', ?, 'synthetic@example.test', 'UTC')",
                id, subject);
        return id;
    }

    private UUID account(String schema, UUID userId, String currency) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO " + schema
                + ".accounts (id, user_id, name, type, currency) VALUES (?, ?, 'Test', 'CASH', ?)",
                id, userId, currency);
        return id;
    }

    private UUID category(String schema, UUID userId, String name) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO " + schema
                + ".categories (id, user_id, name, type) VALUES (?, ?, ?, 'EXPENSE')",
                id, userId, name);
        return id;
    }

    private UUID transaction(String schema, UUID userId, String type, UUID categoryId, UUID reversesId) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO " + schema
                + ".transactions (id, user_id, type, status, category_id, transaction_date, reverses_id)"
                + " VALUES (?, ?, ?, 'POSTED', ?, DATE '2026-01-01', ?)",
                id, userId, type, categoryId, reversesId);
        return id;
    }

    private UUID entry(String schema, UUID userId, UUID transactionId, UUID accountId, String currency) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO " + schema
                + ".ledger_entries (id, user_id, transaction_id, account_id, signed_amount, currency)"
                + " VALUES (?, ?, ?, ?, 1, ?)",
                id, userId, transactionId, accountId, currency);
        return id;
    }
}
