package nest.com.budget_app.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.validation.ValidatorFactory;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import nest.com.budget_app.dtos.FieldErrorItem;
import nest.com.budget_app.dtos.ValidationApiError;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.exceptions.ApiError;
import nest.com.budget_app.exceptions.NotFoundException;
import nest.com.budget_app.exceptions.UnauthorizedException;
import nest.com.budget_app.exceptions.UnsupportedActionException;
import nest.com.budget_app.handlers.GlobalExceptionHandler;
import nest.com.budget_app.utils.JsonUtil;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.provider.Arguments;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.validation.beanvalidation.MethodValidationInterceptor;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

@ExtendWith(MockitoExtension.class)
abstract class BaseControllerTest {

  protected static final UUID USER_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-0c1d2e3f4a5b");
  protected static final UUID ENTITY_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000001");
  protected static final UUID OTHER_ENTITY_ID =
      UUID.fromString("0190a1b2-0000-7000-8000-000000000002");
  protected static final Instant CREATED_AT = Instant.parse("2026-03-01T08:00:00Z");
  protected static final Instant UPDATED_AT = Instant.parse("2026-03-02T09:30:00Z");

  protected final User user = buildUser();

  protected MockMvc mockMvc;

  // ───────── setup ─────────

  protected MockMvc buildMockMvc(Object controller) {
    LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    validator.afterPropertiesSet();
    ValidatorFactory validatorFactory = validator;

    ProxyFactory proxyFactory = new ProxyFactory(controller);
    proxyFactory.setProxyTargetClass(true);
    proxyFactory.addAdvice(new MethodValidationInterceptor(validatorFactory));

    return MockMvcBuilders.standaloneSetup(proxyFactory.getProxy())
        .setControllerAdvice(new GlobalExceptionHandler())
        .setValidator(validator)
        .setMessageConverters(new JacksonJsonHttpMessageConverter(JsonUtil.getMapper()))
        .setCustomArgumentResolvers(new AuthenticatedUserResolver(user))
        .build();
  }

  // ───────── requests ─────────

  protected MockHttpServletResponse performGet(String url) throws Exception {
    return send(get(url));
  }

  protected MockHttpServletResponse performDelete(String url) throws Exception {
    return send(delete(url));
  }

  protected MockHttpServletResponse performPost(String url, Object body) throws Exception {
    return send(post(url).contentType(MediaType.APPLICATION_JSON).content(asJson(body)));
  }

  protected MockHttpServletResponse performPut(String url, Object body) throws Exception {
    return send(put(url).contentType(MediaType.APPLICATION_JSON).content(asJson(body)));
  }

  protected MockHttpServletResponse performRequest(HttpMethod method, String url, Object body)
      throws Exception {
    return send(request(method, url).contentType(MediaType.APPLICATION_JSON).content(asJson(body)));
  }

  // ───────── assertions ─────────

  protected static String bodyOf(MockHttpServletResponse response) throws Exception {
    return response.getContentAsString(StandardCharsets.UTF_8);
  }

  protected void assertStatus(HttpStatus expected, MockHttpServletResponse response) {
    assertEquals(
        expected.value(), response.getStatus(), () -> "Response body: " + safeBody(response));
  }

  protected void assertJson(
      String expectedJson, MockHttpServletResponse response, String... ignoredFields)
      throws Exception {
    String body = bodyOf(response);
    JsonNode expected = JsonUtil.readTree(expectedJson);
    JsonNode actual = JsonUtil.readTree(body);
    if (actual instanceof ObjectNode object) {
      Arrays.stream(ignoredFields).forEach(object::remove);
    }
    assertEquals(expected, actual, () -> "Actual body: " + body);
  }

  protected void assertEmptyBody(MockHttpServletResponse response) throws Exception {
    assertThat(bodyOf(response)).isEmpty();
  }

  protected void assertError(HttpStatus status, String message, MockHttpServletResponse response)
      throws Exception {
    assertStatus(status, response);
    assertEquals(new ApiError(message), JsonUtil.fromJson(bodyOf(response), ApiError.class));
  }

  /** A 400 with an error message */
  protected void assertBadRequest(MockHttpServletResponse response) throws Exception {
    assertStatus(HttpStatus.BAD_REQUEST, response);
    ApiError error = JsonUtil.fromJson(bodyOf(response), ApiError.class);
    assertThat(error.message()).isNotBlank();
  }

  protected void assertBadRequestStartingWith(String prefix, MockHttpServletResponse response)
      throws Exception {
    assertStatus(HttpStatus.BAD_REQUEST, response);
    ApiError error = JsonUtil.fromJson(bodyOf(response), ApiError.class);
    assertThat(error.message()).startsWith(prefix);
  }

  /** A 400 whose validation errors are on exactly these fields (in snake_case). */
  protected void assertValidationFields(
      MockHttpServletResponse response, List<String> expectedFields) throws Exception {
    assertStatus(HttpStatus.BAD_REQUEST, response);
    ValidationApiError error = JsonUtil.fromJson(bodyOf(response), ValidationApiError.class);
    assertThat(error.errors())
        .extracting(FieldErrorItem::field)
        .containsExactlyInAnyOrderElementsOf(expectedFields);
  }

  /**
   * A requested period of null means "the current month", checked against a before/after window.
   */
  protected void assertPeriod(
      YearMonth actual, YearMonth expected, YearMonth before, YearMonth after) {
    if (expected == null) {
      assertThat(actual).isBetween(before, after);
    } else {
      assertEquals(expected, actual);
    }
  }

  // ───────── test data helpers ─────────

  protected static Map<String, Object> with(Map<String, Object> base, Object... keysAndValues) {
    Map<String, Object> copy = new LinkedHashMap<>(base);
    for (int i = 0; i < keysAndValues.length; i += 2) {
      copy.put((String) keysAndValues[i], keysAndValues[i + 1]);
    }
    return copy;
  }

  protected static Map<String, Object> without(Map<String, Object> base, String... keys) {
    Map<String, Object> copy = new LinkedHashMap<>(base);
    Arrays.stream(keys).forEach(copy::remove);
    return copy;
  }

  // ───────── parameters shared by the controller tests ─────────

  /** What a failing service turns into: the exception, the HTTP status and the message. */
  protected static Stream<Arguments> serviceFailures() {
    return Stream.of(
        Arguments.of(
            new NotFoundException("Thing not found."), HttpStatus.NOT_FOUND, "Thing not found."),
        Arguments.of(
            new UnsupportedActionException("Not allowed."), HttpStatus.CONFLICT, "Not allowed."),
        Arguments.of(
            new UnauthorizedException("Not signed in."), HttpStatus.UNAUTHORIZED, "Not signed in."),
        Arguments.of(
            new DataIntegrityViolationException("duplicate key"),
            HttpStatus.CONFLICT,
            "This record already exists."));
  }

  /** Query strings with a period, and the period the controller must ask the service for. */
  protected static Stream<Arguments> periodQueries() {
    return Stream.of(
        Arguments.of("?year=2026&month=MARCH", YearMonth.of(2026, 3)),
        Arguments.of("?year=2000&month=JANUARY", YearMonth.of(2000, 1)),
        Arguments.of("?year=2100&month=DECEMBER", YearMonth.of(2100, 12)),
        // The period is only used when both are given, otherwise it is the current month.
        Arguments.of("?year=2026", null),
        Arguments.of("?month=MARCH", null),
        Arguments.of("", null));
  }

  /** Query strings with a bad period, and the error message they get. */
  protected static Stream<Arguments> invalidPeriodQueries() {
    return Stream.of(
        Arguments.of("?year=1999&month=MARCH", "Invalid request parameter."),
        Arguments.of("?year=2101&month=MARCH", "Invalid request parameter."),
        Arguments.of("?year=abc&month=MARCH", "Invalid path value: 'abc'"),
        Arguments.of("?year=2026&month=NOPE", "Invalid path value: 'NOPE'"));
  }

  /** Bodies that are not valid JSON at all. */
  protected static Stream<String> brokenBodies() {
    return Stream.of("{", "not json", "[1, 2", "");
  }

  // ───────── private helpers ─────────

  private static User buildUser() {
    User user = new User();
    user.setId(USER_ID);
    user.setEmail("alice@example.com");
    user.setUsername("alice");
    user.setFirstName("Alice");
    user.setLastName("Tan");
    user.setCurrency(Currency.getInstance("MYR"));
    return user;
  }

  private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
    return mockMvc.perform(request).andReturn().getResponse();
  }

  /** A String body is sent as it is (to send broken JSON), anything else is serialized. */
  private String asJson(Object body) {
    return body instanceof String text ? text : JsonUtil.toJson(body);
  }

  private String safeBody(MockHttpServletResponse response) {
    try {
      return bodyOf(response);
    } catch (Exception e) {
      return "<unreadable>";
    }
  }

  // ───────── the signed-in user ─────────

  private record AuthenticatedUserResolver(User user) implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
      return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
    }

    @Override
    public Object resolveArgument(
        MethodParameter parameter,
        ModelAndViewContainer mavContainer,
        NativeWebRequest webRequest,
        WebDataBinderFactory binderFactory) {
      return user;
    }
  }
}
