package io.github.slavashilkin.finance.api.identity;

import java.io.IOException;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(locations = "file:../../.env")
@Import(ResourceServerSecurityTest.ProbeController.class)
class ResourceServerSecurityTest {

    private static final String ISSUER = "https://issuer.example.test/realms/finance-local";
    private static final String ENDPOINT = "/api/v1/test-auth";
    private static final KeyPair SIGNING_KEY = newKeyPair();
    private static final HttpServer JWK_SERVER = startJwkServer();

    @Autowired
    MockMvc mvc;

    @DynamicPropertySource
    static void oidcProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> ISSUER);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> "http://127.0.0.1:" + JWK_SERVER.getAddress().getPort() + "/jwks");
        registry.add("finance.security.audience", () -> "finance-api");
    }

    @AfterAll
    static void stopJwkServer() {
        JWK_SERVER.stop(0);
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void privateEndpointRequiresToken() throws Exception {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validSignedTokenCanAccessPrivateEndpoint() throws Exception {
        mvc.perform(get(ENDPOINT).header("Authorization", "Bearer " + token(ISSUER, "finance-api",
                Instant.now().plusSeconds(3600), SIGNING_KEY)))
                .andExpect(status().isOk())
                .andExpect(content().string("synthetic-user"));
    }

    @Test
    void wrongIssuerIsRejected() throws Exception {
        assertUnauthorized(token("https://other.example.test", "finance-api",
                Instant.now().plusSeconds(3600), SIGNING_KEY));
    }

    @Test
    void wrongAudienceIsRejected() throws Exception {
        assertUnauthorized(token(ISSUER, "other-api", Instant.now().plusSeconds(3600), SIGNING_KEY));
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        assertUnauthorized(token(ISSUER, "finance-api", Instant.now().minusSeconds(3600), SIGNING_KEY));
    }

    @Test
    void invalidSignatureIsRejected() throws Exception {
        assertUnauthorized(token(ISSUER, "finance-api", Instant.now().plusSeconds(3600), newKeyPair()));
    }

    @Test
    void malformedTokenIsRejected() throws Exception {
        assertUnauthorized("not-a-jwt");
    }

    private void assertUnauthorized(String token) throws Exception {
        mvc.perform(get(ENDPOINT).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private static KeyPair newKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Could not create test key", ex);
        }
    }

    private static HttpServer startJwkServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            RSAPublicKey publicKey = (RSAPublicKey) SIGNING_KEY.getPublic();
            String jwkSet = "{\"keys\":[{\"kty\":\"RSA\",\"kid\":\"test-key\",\"alg\":\"RS256\",\"use\":\"sig\","
                    + "\"n\":\"" + base64Url(unsigned(publicKey.getModulus())) + "\","
                    + "\"e\":\"" + base64Url(unsigned(publicKey.getPublicExponent())) + "\"}]}";
            byte[] body = jwkSet.getBytes(StandardCharsets.UTF_8);
            server.createContext("/jwks", exchange -> {
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException ex) {
            throw new IllegalStateException("Could not start test JWK server", ex);
        }
    }

    private static byte[] unsigned(BigInteger number) {
        byte[] bytes = number.toByteArray();
        return bytes[0] == 0 ? Arrays.copyOfRange(bytes, 1, bytes.length) : bytes;
    }

    private static String token(String issuer, String audience, Instant expiresAt, KeyPair keyPair) {
        String header = "{\"alg\":\"RS256\",\"kid\":\"test-key\"}";
        String claims = "{\"iss\":\"" + issuer + "\",\"sub\":\"synthetic-user\",\"aud\":[\""
                + audience + "\"],\"iat\":" + Instant.now().minusSeconds(10).getEpochSecond()
                + ",\"exp\":" + expiresAt.getEpochSecond() + "}";
        String signingInput = base64Url(header.getBytes(StandardCharsets.UTF_8)) + "."
                + base64Url(claims.getBytes(StandardCharsets.UTF_8));
        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(keyPair.getPrivate());
            signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            return signingInput + "." + base64Url(signature.sign());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Could not sign test token", ex);
        }
    }

    private static String base64Url(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    @RestController
    static class ProbeController {

        @GetMapping(ENDPOINT)
        String authenticatedSubject(@AuthenticationPrincipal Jwt jwt) {
            return jwt.getSubject();
        }
    }
}
