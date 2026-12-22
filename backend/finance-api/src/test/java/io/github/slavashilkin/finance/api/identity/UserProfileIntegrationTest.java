package io.github.slavashilkin.finance.api.identity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(locations = "file:../../.env")
class UserProfileIntegrationTest {

    private static final String PATH = "/api/v1/users/me";
    private final String issuer = "https://identity.example.test/" + UUID.randomUUID();

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    UserProfileRepository profiles;

    @AfterEach
    void removeSyntheticProfiles() {
        jdbc.update("DELETE FROM users WHERE issuer IN (?, ?)", issuer, issuer + "/other");
    }

    @Test
    void firstRequestCreatesStableProfileWithoutEmail() throws Exception {
        String first = mvc.perform(get(PATH).with(identity(issuer, "alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").isEmpty())
                .andExpect(jsonPath("$.baseCurrency").value("EUR"))
                .andExpect(jsonPath("$.timezone").value("UTC"))
                .andReturn().getResponse().getContentAsString();
        String second = mvc.perform(get(PATH).with(identity(issuer, "alice")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(second).isEqualTo(first);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE issuer = ? AND subject = ?",
                Integer.class, issuer, "alice")).isEqualTo(1);
    }

    @Test
    void settingsBelongOnlyToValidatedIssuerAndSubject() throws Exception {
        mvc.perform(patch(PATH).with(identity(issuer, "alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"baseCurrency\":\"USD\",\"timezone\":\"Europe/Tallinn\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.baseCurrency").value("USD"))
                .andExpect(jsonPath("$.timezone").value("Europe/Tallinn"));

        mvc.perform(get(PATH).with(identity(issuer, "bob")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.baseCurrency").value("EUR"))
                .andExpect(jsonPath("$.timezone").value("UTC"));
        mvc.perform(get(PATH).with(identity(issuer + "/other", "alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.baseCurrency").value("EUR"));

        mvc.perform(patch(PATH).with(identity(issuer, "alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timezone\":\"UTC\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.baseCurrency").value("USD"))
                .andExpect(jsonPath("$.timezone").value("UTC"));
    }

    @Test
    void invalidSettingsDoNotChangeProfile() throws Exception {
        mvc.perform(patch(PATH).with(identity(issuer, "alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"baseCurrency\":\"GBP\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Unsupported baseCurrency"));
        mvc.perform(patch(PATH).with(identity(issuer, "alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timezone\":\"not/a-zone\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid timezone"));
        mvc.perform(patch(PATH).with(identity(issuer, "alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE issuer = ?",
                Integer.class, issuer)).isZero();
    }

    @Test
    void profileRequiresAuthentication() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(patch(PATH).contentType(MediaType.APPLICATION_JSON)
                .content("{\"timezone\":\"UTC\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void concurrentFirstRequestsKeepOneApplicationUserId() throws Exception {
        try (var executor = Executors.newFixedThreadPool(4)) {
            List<Future<UserProfile>> results = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                results.add(executor.submit(() -> profiles.findOrCreate(issuer, "alice", null)));
            }
            List<UUID> ids = new ArrayList<>();
            for (Future<UserProfile> result : results) {
                ids.add(result.get().id());
            }
            assertThat(ids).containsOnly(ids.getFirst());
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE issuer = ? AND subject = ?",
                Integer.class, issuer, "alice")).isEqualTo(1);
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor
            identity(String issuer, String subject) {
        return jwt().jwt(token -> token.claim("iss", issuer).claim("sub", subject));
    }
}
