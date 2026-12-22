package io.github.slavashilkin.finance.api.identity;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class UserProfileRepository {

    private static final RowMapper<UserProfile> PROFILE_MAPPER = (row, number) -> new UserProfile(
            row.getObject("id", UUID.class), row.getString("email"),
            row.getString("base_currency"), row.getString("timezone"),
            row.getString("display_name"));

    private final JdbcTemplate jdbc;

    UserProfileRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public UserProfile findOrCreate(String issuer, String subject, String email) {
        jdbc.update("""
                INSERT INTO users (id, issuer, subject, email)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (issuer, subject) DO NOTHING
                """, UUID.randomUUID(), issuer, subject, email);
        return find(issuer, subject);
    }

    @Transactional
    public UserProfile updateSettings(UUID userId, String baseCurrency, String timezone) {
        jdbc.update("""
                UPDATE users
                SET base_currency = COALESCE(?, base_currency),
                    timezone = COALESCE(?, timezone),
                    updated_at = now()
                WHERE id = ?
                """, baseCurrency, timezone, userId);
        return jdbc.queryForObject("""
                SELECT id, email, base_currency, timezone, display_name
                FROM users WHERE id = ?
                """, PROFILE_MAPPER, userId);
    }

    private UserProfile find(String issuer, String subject) {
        return jdbc.queryForObject("""
                SELECT id, email, base_currency, timezone, display_name
                FROM users WHERE issuer = ? AND subject = ?
                """, PROFILE_MAPPER, issuer, subject);
    }
}
