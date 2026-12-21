package nest.com.budget_app.configs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.temporal.TemporalAccessor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

class JpaAuditingConfigTest {

  private final JpaAuditingConfig config = new JpaAuditingConfig();

  @Test
  void auditingDateTimeProvider_ShouldProvideTheCurrentInstant() {
    Instant before = Instant.now();
    TemporalAccessor now = config.auditingDateTimeProvider().getNow().orElseThrow();
    Instant after = Instant.now();

    Instant instant = assertInstanceOf(Instant.class, now);
    assertThat(instant).isBetween(before, after);
  }

  @Test
  void enableJpaAuditing_ShouldPointAtTheDateTimeProviderBean() throws NoSuchMethodException {
    EnableJpaAuditing annotation = JpaAuditingConfig.class.getAnnotation(EnableJpaAuditing.class);
    Method beanMethod = JpaAuditingConfig.class.getDeclaredMethod("auditingDateTimeProvider");

    assertNotNull(annotation);
    assertAll(
        () -> assertEquals("auditingDateTimeProvider", annotation.dateTimeProviderRef()),
        () -> assertNotNull(beanMethod.getAnnotation(Bean.class)));
  }
}
