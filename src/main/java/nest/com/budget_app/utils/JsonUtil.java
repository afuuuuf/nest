package nest.com.budget_app.utils;

import java.time.Month;
import lombok.experimental.UtilityClass;
import nest.com.budget_app.serializers.MonthNameSerializer;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

/** JSON helpers, configured the same way as {@code spring.jackson} in application.yaml. */
@UtilityClass
public class JsonUtil {

  private static final JsonMapper JSON_MAPPER =
      JsonMapper.builder()
          .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
          .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
          .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
          .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
          .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
          .addModule(new SimpleModule().addSerializer(Month.class, new MonthNameSerializer()))
          .build();

  public static JsonMapper getMapper() {
    return JSON_MAPPER;
  }

  public static String toJson(Object value) {
    try {
      return JSON_MAPPER.writeValueAsString(value);
    } catch (JacksonException e) {
      throw new IllegalStateException("Failed to write JSON.", e);
    }
  }

  public static <T> T fromJson(String json, Class<T> type) {
    try {
      return JSON_MAPPER.readValue(json, type);
    } catch (JacksonException e) {
      throw new IllegalArgumentException("Failed to read JSON as " + type.getSimpleName() + ".", e);
    }
  }

  public static JsonNode readTree(String json) {
    try {
      return JSON_MAPPER.readTree(json);
    } catch (JacksonException e) {
      throw new IllegalArgumentException("Failed to read JSON.", e);
    }
  }
}
