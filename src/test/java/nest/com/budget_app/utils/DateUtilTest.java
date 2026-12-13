package nest.com.budget_app.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DateUtilTest {

  private static final ZoneId LOCAL_TIMEZONE = ZoneId.of("Asia/Kuala_Lumpur");

  @Test
  void getCurrentTimeShouldReturnTimeInKualaLumpur() {
    ZonedDateTime currentTime = DateUtil.getCurrentTime();
    assertEquals(currentTime.getZone(), LOCAL_TIMEZONE);
  }
}
