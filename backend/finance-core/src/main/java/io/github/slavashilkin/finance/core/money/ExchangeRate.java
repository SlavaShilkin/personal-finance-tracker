package io.github.slavashilkin.finance.core.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.regex.Pattern;

public record ExchangeRate(CurrencyUnit base, CurrencyUnit quote, BigDecimal value) {

    public static final int MAX_SCALE = 12;
    public static final RoundingMode CONVERSION_ROUNDING = RoundingMode.HALF_EVEN;
    private static final BigDecimal MAX_VALUE = new BigDecimal("1000000000000");
    private static final Pattern DECIMAL_STRING = Pattern.compile("(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,12})?");

    public ExchangeRate {
        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(quote, "quote");
        Objects.requireNonNull(value, "value");
        if (base == quote) {
            throw new IllegalArgumentException("Exchange rate currencies must differ");
        }
        if (value.signum() <= 0 || value.scale() > MAX_SCALE || value.compareTo(MAX_VALUE) >= 0) {
            throw new IllegalArgumentException("Exchange rate exceeds supported range or scale");
        }
    }

    public static ExchangeRate parse(CurrencyUnit base, CurrencyUnit quote, String decimal) {
        if (decimal == null || !DECIMAL_STRING.matcher(decimal).matches()) {
            throw new IllegalArgumentException("Rate must be a plain positive decimal string with at most twelve fractional digits");
        }
        return new ExchangeRate(base, quote, new BigDecimal(decimal));
    }

    public Money convert(Money source) {
        Objects.requireNonNull(source, "source");
        if (source.currency() != base) {
            throw new IllegalArgumentException("Source currency does not match exchange rate base");
        }
        BigDecimal converted = source.amount().multiply(value).setScale(Money.SCALE, CONVERSION_ROUNDING);
        return new Money(converted, quote);
    }

    public ExchangeRate inverse() {
        BigDecimal inverse = BigDecimal.ONE.divide(value, MAX_SCALE, CONVERSION_ROUNDING);
        return new ExchangeRate(quote, base, inverse);
    }
}
