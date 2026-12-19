package nest.com.budget_app.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DateUtilTest {

  private static final ZoneId LOCAL_TIMEZONE = ZoneId.of("Asia/Kuala_Lumpur");

  @Test
  void getCurrentTime_ShouldReturnTimeInKualaLumpur() {
    ZonedDateTime before = ZonedDateTime.now(LOCAL_TIMEZONE);
    ZonedDateTime currentTime = DateUtil.getCurrentTime();
    ZonedDateTime after = ZonedDateTime.now(LOCAL_TIMEZONE);

    assertAll(
        () -> assertEquals(LOCAL_TIMEZONE, currentTime.getZone()),
        () -> assertFalse(currentTime.isBefore(before)),
        () -> assertFalse(currentTime.isAfter(after)));
  }

  @Test
  void getTodayDate_ShouldReturnTodayInKualaLumpur() {
    LocalDate before = ZonedDateTime.now(LOCAL_TIMEZONE).toLocalDate();
    LocalDate today = DateUtil.getTodayDate();
    LocalDate after = ZonedDateTime.now(LOCAL_TIMEZONE).toLocalDate();

    assertThat(today).isBetween(before, after);
  }

  @Test
  void getCurrentMonth_ShouldReturnTheCurrentMonthInKualaLumpur() {
    var before = ZonedDateTime.now(LOCAL_TIMEZONE).getMonth();
    var month = DateUtil.getCurrentMonth();
    var after = ZonedDateTime.now(LOCAL_TIMEZONE).getMonth();

    assertThat(month).isIn(before, after);
  }

  @Test
  void getCurrentYear_ShouldReturnTheCurrentYearInKualaLumpur() {
    int before = ZonedDateTime.now(LOCAL_TIMEZONE).getYear();
    int year = DateUtil.getCurrentYear();
    int after = ZonedDateTime.now(LOCAL_TIMEZONE).getYear();

    assertThat(year).isBetween(before, after);
  }

  @Test
  void getCurrentYearMonth_ShouldReturnTheCurrentYearAndMonthInKualaLumpur() {
    YearMonth before = YearMonth.now(LOCAL_TIMEZONE);
    YearMonth yearMonth = DateUtil.getCurrentYearMonth();
    YearMonth after = YearMonth.now(LOCAL_TIMEZONE);

    assertThat(yearMonth).isBetween(before, after);
  }

  @ParameterizedTest
  @CsvSource({
    "2026-03-02, 2026-03-01, true",
    "2027-01-01, 2026-12-31, true",
    "2026-03-01, 2026-03-01, false",
    "2026-02-28, 2026-03-01, false",
    "2025-12-31, 2026-01-01, false"
  })
  void isAfterDate_ShouldBeTrueOnlyWhenTheFirstDateIsStrictlyLater(
      LocalDate exactDate, LocalDate targetDate, boolean expected) {
    assertEquals(expected, DateUtil.isAfterDate(exactDate, targetDate));
  }

  @ParameterizedTest
  @CsvSource({
    // Kuala Lumpur is UTC+8, so local midnight is 16:00 UTC of the previous day.
    "2026-03, 2026-02-28T16:00:00Z",
    "2026-01, 2025-12-31T16:00:00Z",
    "2026-12, 2026-11-30T16:00:00Z"
  })
  void startOfMonth_ShouldBeMidnightOfTheFirstDayInKualaLumpur(
      YearMonth yearMonth, Instant expected) {
    assertEquals(expected, DateUtil.startOfMonth(yearMonth));
  }

  @ParameterizedTest
  @CsvSource({
    "2026-03, 2026-03-31T16:00:00Z",
    "2026-02, 2026-02-28T16:00:00Z",
    "2026-12, 2026-12-31T16:00:00Z"
  })
  void endOfMonth_ShouldBeTheStartOfTheNextMonth(YearMonth yearMonth, Instant expected) {
    assertAll(
        () -> assertEquals(expected, DateUtil.endOfMonth(yearMonth)),
        () -> assertEquals(DateUtil.startOfMonth(yearMonth.plusMonths(1)), expected));
  }

  @ParameterizedTest
  @CsvSource({
    "2026-03-31T15:59:59Z, 2026-03-31",
    "2026-03-31T16:00:00Z, 2026-04-01",
    "2026-12-31T16:00:00Z, 2027-01-01",
    "2026-03-15T00:00:00Z, 2026-03-15"
  })
  void toLocalDate_ShouldConvertToTheDateInKualaLumpur(Instant instant, LocalDate expected) {
    assertEquals(expected, DateUtil.toLocalDate(instant));
  }
}
