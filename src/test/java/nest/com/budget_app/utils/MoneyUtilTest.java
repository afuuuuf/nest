package nest.com.budget_app.utils;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.Currency;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyUtilTest {

  @Test
  void defaultCurrency_ShouldBeMalaysianRinggit() {
    assertAll(
        () -> assertEquals("MYR", MoneyUtil.DEFAULT_CURRENCY.getCurrencyCode()),
        () -> assertEquals(2, MoneyUtil.DEFAULT_CURRENCY.getDefaultFractionDigits()));
  }

  @ParameterizedTest
  @CsvSource({"MYR", "USD", "SGD", "JPY"})
  void getCurrency_ShouldReturnTheCurrencyForAValidCode(String code) {
    Currency currency = MoneyUtil.getCurrency(code);

    assertEquals(code, currency.getCurrencyCode());
  }

  @Test
  void getCurrency_ShouldReturnTheSameInstanceAsTheDefaultForMyr() {
    assertSame(MoneyUtil.DEFAULT_CURRENCY, MoneyUtil.getCurrency("MYR"));
  }

  @ParameterizedTest
  @CsvSource({"ABC", "myr", "MY", "''"})
  void getCurrency_ShouldRejectAnInvalidCode(String code) {
    assertThrows(IllegalArgumentException.class, () -> MoneyUtil.getCurrency(code));
  }

  @Test
  void getCurrency_ShouldRejectNull() {
    assertThrows(NullPointerException.class, () -> MoneyUtil.getCurrency(null));
  }

  @ParameterizedTest
  @CsvSource({
    "12.34, 1234",
    "100, 10000",
    "0, 0",
    "0.01, 1",
    "-5.5, -550",
    "1.230, 123",
    "92233720368547758.07, 9223372036854775807"
  })
  void toMinorUnits_ShouldMoveTheDecimalPointTwoPlacesRight(BigDecimal major, long expected) {
    assertEquals(expected, MoneyUtil.toMinorUnits(major));
  }

  @ParameterizedTest
  @CsvSource({"1.234", "0.001", "-0.005"})
  void toMinorUnits_ShouldRejectAmountsWithFractionsOfACent(BigDecimal major) {
    assertThrows(ArithmeticException.class, () -> MoneyUtil.toMinorUnits(major));
  }

  @Test
  void toMinorUnits_ShouldRejectAmountsThatOverflowALong() {
    BigDecimal tooBig = new BigDecimal("92233720368547758.08");

    assertThrows(ArithmeticException.class, () -> MoneyUtil.toMinorUnits(tooBig));
  }

  @ParameterizedTest
  @CsvSource({
    "1234, 12.34",
    "5, 0.05",
    "0, 0.00",
    "100, 1.00",
    "-550, -5.50",
    "9223372036854775807, 92233720368547758.07"
  })
  void toMajorUnits_ShouldMoveTheDecimalPointTwoPlacesLeft(long minor, BigDecimal expected) {
    BigDecimal major = MoneyUtil.toMajorUnits(minor);

    assertAll(() -> assertEquals(expected, major), () -> assertEquals(2, major.scale()));
  }

  @ParameterizedTest
  @CsvSource({"0", "1", "99", "1234", "-1234", "9223372036854775807", "-9223372036854775808"})
  void minorAndMajorUnits_ShouldRoundTrip(long minor) {
    assertEquals(minor, MoneyUtil.toMinorUnits(MoneyUtil.toMajorUnits(minor)));
  }
}
