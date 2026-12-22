package io.github.slavashilkin.finance.api.identity;

import java.util.UUID;

public record UserProfile(UUID id, String email, String baseCurrency, String timezone, String displayName) {
}
