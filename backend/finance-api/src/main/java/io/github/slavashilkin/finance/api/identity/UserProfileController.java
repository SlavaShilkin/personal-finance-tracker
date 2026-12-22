package io.github.slavashilkin.finance.api.identity;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
class UserProfileController {

    private static final Set<String> CURRENCIES = Set.of("EUR", "USD", "UAH");

    private final UserProfileRepository profiles;
    private final CurrentUser currentUser;

    UserProfileController(UserProfileRepository profiles, CurrentUser currentUser) {
        this.profiles = profiles;
        this.currentUser = currentUser;
    }

    @GetMapping
    UserProfile get() {
        return currentUser.profile();
    }

    @PatchMapping
    UserProfile update(@RequestBody SettingsUpdate settings) {
        if (settings.baseCurrency() == null && settings.timezone() == null) {
            throw new InvalidSettingsException("Supply baseCurrency or timezone");
        }
        if (settings.baseCurrency() != null && !CURRENCIES.contains(settings.baseCurrency())) {
            throw new InvalidSettingsException("Unsupported baseCurrency");
        }
        if (settings.timezone() != null) {
            try {
                if (!settings.timezone().equals(settings.timezone().trim())) {
                    throw new InvalidSettingsException("Invalid timezone");
                }
                ZoneId.of(settings.timezone());
            } catch (DateTimeException ex) {
                throw new InvalidSettingsException("Invalid timezone");
            }
        }
        return profiles.updateSettings(currentUser.id(), settings.baseCurrency(), settings.timezone());
    }

    @ExceptionHandler(InvalidSettingsException.class)
    ProblemDetail invalidSettings(InvalidSettingsException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    record SettingsUpdate(String baseCurrency, String timezone) {
    }

    private static class InvalidSettingsException extends RuntimeException {
        InvalidSettingsException(String message) {
            super(message);
        }
    }
}
