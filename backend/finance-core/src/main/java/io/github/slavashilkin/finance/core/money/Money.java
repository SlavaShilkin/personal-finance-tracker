package io.github.slavashilkin.finance.core.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.regex.Pattern;

public record Money(BigDecimal amount, CurrencyUnit currency) {

    public static final int SCALE = 2;
    private static final BigDecimal MAX_ABSOLUTE = new BigDecimal("100000000000000000");
    private static final Pattern DECIMAL_STRING = Pattern.compile("-?(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]{1,2})?");

    public Money {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
        if (amount.scale() > SCALE || amount.abs().compareTo(MAX_ABSOLUTE) >= 0) {
            throw new IllegalArgumentException("Money amount exceeds supported precision or scale");
        }
        amount = amount.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    public static Money parse(String decimal, CurrencyUnit currency) {
        if (decimal == null || !DECIMAL_STRING.matcher(decimal).matches()) {
            throw new IllegalArgumentException("Amount must be a plain decimal string with at most two fractional digits");
        }
        return new Money(new BigDecimal(decimal), currency);
    }

    public static Money positive(String decimal, CurrencyUnit currency) {
        Money money = parse(decimal, currency);
        if (money.amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        return money;
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    public Money negate() {
        return new Money(amount.negate(), currency);
    }

    public String toDecimalString() {
        return amount.toPlainString();
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "other");
        if (currency != other.currency) {
            throw new IllegalArgumentException("Currencies must match");
        }
    }
}
