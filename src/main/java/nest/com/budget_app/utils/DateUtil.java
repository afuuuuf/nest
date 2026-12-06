package nest.com.budget_app.utils;

import java.time.*;
import lombok.experimental.UtilityClass;
import nest.com.budget_app.constants.DateConstants;

@UtilityClass
public class DateUtil {
  private static final ZoneId LOCAL_TIMEZONE = ZoneId.of("Asia/Kuala_Lumpur");

  public ZonedDateTime getCurrentTime() {
    return ZonedDateTime.now(LOCAL_TIMEZONE);
  }

  public LocalDate getTodayDate() {
    return getCurrentTime().toLocalDate();
  }

  public boolean isAfterDate(LocalDate exactDate, LocalDate targetDate) {
    return exactDate.isAfter(targetDate);
  }

  public Month getCurrentMonth() {
    return getCurrentTime().getMonth();
  }

  public int getCurrentYear() {
    return getCurrentTime().getYear();
  }

  public YearMonth getCurrentYearMonth() {
    return YearMonth.now(LOCAL_TIMEZONE);
  }

  public Instant startOfMonth(YearMonth yearMonth) {
    return yearMonth
        .atDay(DateConstants.FIRST_DAY_OF_THE_MONTH)
        .atStartOfDay(LOCAL_TIMEZONE)
        .toInstant();
  }

  public Instant endOfMonth(YearMonth yearMonth) {
    return startOfMonth(yearMonth.plusMonths(DateConstants.ADD_ONE_MONTH_FROM_CURRENT_MONTH));
  }

  public LocalDate toLocalDate(Instant instant) {
    return instant.atZone(LOCAL_TIMEZONE).toLocalDate();
  }
}
