package io.github.slavashilkin.finance.api.identity;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CurrentUser {

    private final UserProfileRepository profiles;

    CurrentUser(UserProfileRepository profiles) {
        this.profiles = profiles;
    }

    public UUID id() {
        return profile().id();
    }

    public UserProfile profile() {
        Jwt jwt = token();
        String issuer = jwt.getClaimAsString("iss");
        String subject = jwt.getSubject();
        if (issuer == null || issuer.isBlank() || subject == null || subject.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return profiles.findOrCreate(issuer, subject, jwt.getClaimAsString("email"));
    }

    private Jwt token() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken authentication
                && authentication.isAuthenticated()) {
            return authentication.getToken();
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
}
