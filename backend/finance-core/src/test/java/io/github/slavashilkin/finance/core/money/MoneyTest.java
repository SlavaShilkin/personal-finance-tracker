package io.github.slavashilkin.finance.core.money;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MoneyTest {

    @Test
    void parsesPlainDecimalAndNormalizesOutputToTwoPlaces() {
        assertEquals("12.30", Money.parse("12.3", CurrencyUnit.EUR).toDecimalString());
        assertEquals("0.00", Money.parse("0", CurrencyUnit.UAH).toDecimalString());
        assertEquals("-0.01", Money.parse("-0.01", CurrencyUnit.USD).toDecimalString());
        assertEquals("99999999999999999.99",
                Money.parse("99999999999999999.99", CurrencyUnit.EUR).toDecimalString());
    }

    @Test
    void rejectsExcessPrecisionAndNonDecimalInputWithoutRounding() {
        assertThrows(IllegalArgumentException.class, () -> Money.parse("1.230", CurrencyUnit.EUR));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("0.001", CurrencyUnit.EUR));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("1e2", CurrencyUnit.EUR));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("100000000000000000", CurrencyUnit.EUR));
        assertThrows(IllegalArgumentException.class,
                () -> new Money(new BigDecimal("1.230"), CurrencyUnit.EUR));
    }

    @Test
    void positiveInputRequiresAnAmountAboveZero() {
        assertEquals("0.01", Money.positive("0.01", CurrencyUnit.EUR).toDecimalString());
        assertThrows(IllegalArgumentException.class, () -> Money.positive("0", CurrencyUnit.EUR));
        assertThrows(IllegalArgumentException.class, () -> Money.positive("-1", CurrencyUnit.EUR));
    }

    @Test
    void arithmeticIsExactAndCurrencyScoped() {
        Money tenCents = Money.parse("0.10", CurrencyUnit.EUR);
        Money twentyCents = Money.parse("0.20", CurrencyUnit.EUR);
        assertEquals("0.30", tenCents.add(twentyCents).toDecimalString());
        assertEquals("-0.10", tenCents.subtract(twentyCents).toDecimalString());
        assertEquals("-0.20", twentyCents.negate().toDecimalString());
        assertThrows(IllegalArgumentException.class,
                () -> tenCents.add(Money.parse("0.10", CurrencyUnit.USD)));
    }
}
