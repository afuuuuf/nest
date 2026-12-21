package nest.com.budget_app.configs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

import java.util.List;
import nest.com.budget_app.security.JwtAuthenticationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

class SecurityConfigTest {

  private final SecurityConfig securityConfig =
      new SecurityConfig(mock(JwtAuthenticationFilter.class));

  @Test
  void corsConfigurationSource_ShouldRegisterASingleConfigurationForEveryPath() {
    UrlBasedCorsConfigurationSource source = corsSource();

    assertThat(source.getCorsConfigurations()).containsOnlyKeys("/**");
  }

  @Test
  void corsConfiguration_ShouldDescribeTheAllowedOriginMethodsAndHeaders() {
    CorsConfiguration config = corsConfiguration();

    assertThat(config.getAllowedOrigins()).containsExactly("http://localhost:5173");
    assertThat(config.getAllowedMethods())
        .containsExactly(
            HttpMethod.GET.name(),
            HttpMethod.POST.name(),
            HttpMethod.PUT.name(),
            HttpMethod.DELETE.name(),
            HttpMethod.OPTIONS.name());
    assertThat(config.getAllowedHeaders())
        .containsExactly(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE);
    assertEquals(3600L, config.getMaxAge());
    assertNull(config.getAllowCredentials());
  }

  @Test
  void corsConfiguration_ShouldOnlyAcceptTheFrontendOrigin() {
    CorsConfiguration config = corsConfiguration();

    assertEquals("http://localhost:5173", config.checkOrigin("http://localhost:5173"));
    assertNull(config.checkOrigin("http://localhost:3000"));
    assertNull(config.checkOrigin("https://evil.example"));
    assertNull(config.checkOrigin(null));
  }

  @Test
  void corsConfiguration_ShouldOnlyAcceptTheListedMethods() {
    CorsConfiguration config = corsConfiguration();

    for (HttpMethod allowed :
        List.of(
            HttpMethod.GET,
            HttpMethod.POST,
            HttpMethod.PUT,
            HttpMethod.DELETE,
            HttpMethod.OPTIONS)) {
      assertNotNull(config.checkHttpMethod(allowed), allowed + " should be allowed");
    }
    assertNull(config.checkHttpMethod(HttpMethod.PATCH));
    assertNull(config.checkHttpMethod(HttpMethod.HEAD));
  }

  @Test
  void corsConfiguration_ShouldOnlyAcceptTheListedHeaders() {
    CorsConfiguration config = corsConfiguration();
    assertThat(config.checkHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE)))
        .containsExactly(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE);

    assertThat(config.checkHeaders(List.of(HttpHeaders.AUTHORIZATION, "X-Custom-Header")))
        .containsExactly(HttpHeaders.AUTHORIZATION);
  }

  @Test
  void corsConfigurationSource_ShouldAcceptEveryConfiguredOrigin() {
    var source =
        (UrlBasedCorsConfigurationSource)
            securityConfig.corsConfigurationSource(
                new String[] {"https://a.example", "https://b.example"});

    assertThat(source.getCorsConfigurations().get("/**").getAllowedOrigins())
        .containsExactly("https://a.example", "https://b.example");
  }

  private UrlBasedCorsConfigurationSource corsSource() {
    CorsConfigurationSource source =
        securityConfig.corsConfigurationSource(new String[] {"http://localhost:5173"});
    return assertInstanceOf(UrlBasedCorsConfigurationSource.class, source);
  }

  private CorsConfiguration corsConfiguration() {
    return corsSource().getCorsConfigurations().get("/**");
  }
}
