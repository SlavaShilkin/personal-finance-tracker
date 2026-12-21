package io.github.slavashilkin.finance.core.money;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExchangeRateTest {

    @Test
    void conversionUsesHalfEvenOnlyAtCurrencyScale() {
        ExchangeRate up = ExchangeRate.parse(CurrencyUnit.EUR, CurrencyUnit.USD, "1.10");
        ExchangeRate down = ExchangeRate.parse(CurrencyUnit.EUR, CurrencyUnit.USD, "0.90");
        Money fiveCents = Money.parse("0.05", CurrencyUnit.EUR);
        assertEquals("0.06", up.convert(fiveCents).toDecimalString());
        assertEquals("0.04", down.convert(fiveCents).toDecimalString());
        ExchangeRate tiny = ExchangeRate.parse(CurrencyUnit.EUR, CurrencyUnit.USD, "0.10");
        assertEquals("0.00", tiny.convert(Money.parse("0.01", CurrencyUnit.EUR)).toDecimalString());
    }

    @Test
    void inverseRateReversesCurrencyDirection() {
        ExchangeRate rate = ExchangeRate.parse(CurrencyUnit.EUR, CurrencyUnit.USD, "2");
        ExchangeRate inverse = rate.inverse();
        assertEquals(new BigDecimal("0.500000000000"), inverse.value());
        assertEquals("1.00", inverse.convert(Money.parse("2.00", CurrencyUnit.USD)).toDecimalString());
    }

    @Test
    void rejectsInvalidRatesAndCurrencyMismatch() {
        assertThrows(IllegalArgumentException.class,
                () -> ExchangeRate.parse(CurrencyUnit.EUR, CurrencyUnit.USD, "0"));
        assertThrows(IllegalArgumentException.class,
                () -> ExchangeRate.parse(CurrencyUnit.EUR, CurrencyUnit.USD, "0.1234567890123"));
        assertThrows(IllegalArgumentException.class,
                () -> ExchangeRate.parse(CurrencyUnit.EUR, CurrencyUnit.EUR, "1"));
        assertThrows(IllegalArgumentException.class,
                () -> ExchangeRate.parse(CurrencyUnit.EUR, CurrencyUnit.USD, "2")
                        .convert(Money.parse("1", CurrencyUnit.USD)));
    }
}
