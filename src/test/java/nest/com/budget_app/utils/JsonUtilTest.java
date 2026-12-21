package nest.com.budget_app.utils;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.time.Month;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

class JsonUtilTest {

  private static final Sample SAMPLE =
      new Sample(Month.MARCH, Instant.parse("2026-03-01T08:00:00Z"), 1_250);
  private static final String SAMPLE_JSON =
      "{\"created_month\":\"MARCH\",\"created_at\":\"2026-03-01T08:00:00Z\",\"total_amount\":1250}";

  @Test
  void toJson_ShouldWriteSnakeCaseNamesAndIsoDates() {
    assertEquals(SAMPLE_JSON, JsonUtil.toJson(SAMPLE));
  }

  @Test
  void toJson_ShouldThrowWhenTheValueCannotBeWritten() {
    Unwritable value = new Unwritable();

    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> JsonUtil.toJson(value));

    assertInstanceOf(JacksonException.class, thrown.getCause());
  }

  @Test
  void fromJson_ShouldReadTheValue() {
    assertEquals(SAMPLE, JsonUtil.fromJson(SAMPLE_JSON, Sample.class));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "not json",
        "{\"unexpected_field\":1}",
        "{\"total_amount\":1.5}",
        "{\"total_amount\":\"1250\"}"
      })
  void fromJson_ShouldThrowForJsonItDoesNotAccept(String json) {
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> JsonUtil.fromJson(json, Sample.class));

    assertAll(
        () -> assertEquals("Failed to read JSON as Sample.", thrown.getMessage()),
        () -> assertInstanceOf(JacksonException.class, thrown.getCause()));
  }

  @Test
  void readTree_ShouldReadTheTree() {
    assertEquals("MARCH", JsonUtil.readTree(SAMPLE_JSON).get("created_month").asString());
  }

  @Test
  void readTree_ShouldThrowForBrokenJson() {
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> JsonUtil.readTree("{"));

    assertInstanceOf(JacksonException.class, thrown.getCause());
  }

  @Test
  void getMapper_ShouldReturnTheSharedMapper() {
    assertEquals(SAMPLE_JSON, JsonUtil.getMapper().writeValueAsString(SAMPLE));
  }

  private record Sample(
      @JsonSerialize(using = ToStringSerializer.class) Month createdMonth,
      Instant createdAt,
      int totalAmount) {}

  private static class Unwritable {
    public String getValue() {
      throw new IllegalStateException("cannot be read");
    }
  }
}
