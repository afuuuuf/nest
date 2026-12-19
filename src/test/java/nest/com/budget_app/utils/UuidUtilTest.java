package nest.com.budget_app.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class UuidUtilTest {

  private static final int TIMESTAMP_SHIFT = 16; // the first 48 bits of a UUIDv7 are the timestamp

  @Test
  void uuidV7_ShouldReturnAValidVersion7Uuid() {
    String value = UuidUtil.uuidV7();
    UUID uuid = UUID.fromString(value);

    assertAll(
        () -> assertEquals(value, uuid.toString()),
        () -> assertEquals(7, uuid.version()),
        () -> assertEquals(2, uuid.variant()));
  }

  @Test
  void uuidV7_ShouldEmbedTheCurrentTimeInMilliseconds() {
    long before = System.currentTimeMillis();
    UUID uuid = UUID.fromString(UuidUtil.uuidV7());
    long after = System.currentTimeMillis();

    long timestamp = uuid.getMostSignificantBits() >>> TIMESTAMP_SHIFT;

    assertThat(timestamp).isBetween(before, after);
  }

  @Test
  void uuidV7_ShouldGenerateUniqueValues() {
    Set<String> ids =
        IntStream.range(0, 1_000).mapToObj(i -> UuidUtil.uuidV7()).collect(Collectors.toSet());

    assertThat(ids).hasSize(1_000);
  }
}
