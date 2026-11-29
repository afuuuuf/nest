package nest.com.budget_app.utils;

import java.math.BigDecimal;
import java.util.Currency;
import lombok.experimental.UtilityClass;

@UtilityClass
public class MoneyUtil {
  public static final Currency DEFAULT_CURRENCY = Currency.getInstance("MYR");
  private static final int DIGITS = DEFAULT_CURRENCY.getDefaultFractionDigits();

  public static Currency getCurrency(String currencyCode) {
    return Currency.getInstance(currencyCode);
  }

  public static long toMinorUnits(BigDecimal major) {
    return major.movePointRight(DIGITS).longValueExact();
  }

  public static BigDecimal toMajorUnits(long minor) {
    return BigDecimal.valueOf(minor, DIGITS);
  }
}
