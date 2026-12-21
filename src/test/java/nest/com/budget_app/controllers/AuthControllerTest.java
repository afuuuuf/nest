package nest.com.budget_app.controllers;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import nest.com.budget_app.controllers.dtos.responses.AuthResponse;
import nest.com.budget_app.dtos.AuthDto;
import nest.com.budget_app.mappers.AuthMapper;
import nest.com.budget_app.services.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;

class AuthControllerTest extends BaseControllerTest {

  private static final String AUTH_ENDPOINT = "/auth";
  private static final String REGISTER_SUFFIX = "/register";
  private static final String LOGIN_SUFFIX = "/login";
  private static final String REFRESH_SUFFIX = "/refresh";
  private static final AuthResponse AUTH_RESPONSE =
      new AuthResponse("access.token.value", "refresh.token.value", "bearer");
  private static final String AUTH_RESPONSE_JSON =
      """
      {"access_token":"access.token.value","refresh_token":"refresh.token.value","token_type":"bearer"}
      """;

  @Mock private AuthService authService;

  @BeforeEach
  void setUp() {
    mockMvc = buildMockMvc(new AuthController(authService, Mappers.getMapper(AuthMapper.class)));
  }

  // ───────── POST /auth/register ─────────

  @Test
  void register_ShouldReturn200WithTheTokens() throws Exception {
    when(authService.register(any(AuthDto.class))).thenReturn(AUTH_RESPONSE);

    MockHttpServletResponse response =
        performPost(AUTH_ENDPOINT + REGISTER_SUFFIX, validRegisterBody());

    assertStatus(HttpStatus.OK, response);
    assertJson(AUTH_RESPONSE_JSON, response);
  }

  @Test
  void register_ShouldPassTheRequestFieldsToTheService() throws Exception {
    when(authService.register(any(AuthDto.class))).thenReturn(AUTH_RESPONSE);

    performPost(AUTH_ENDPOINT + REGISTER_SUFFIX, validRegisterBody());

    ArgumentCaptor<AuthDto> captor = ArgumentCaptor.forClass(AuthDto.class);
    verify(authService).register(captor.capture());
    AuthDto dto = captor.getValue();
    assertAll(
        () -> assertEquals("alice@example.com", dto.getEmail()),
        () -> assertEquals("s3cret-pass", dto.getPassword()),
        () -> assertEquals("alice", dto.getUsername()),
        () -> assertEquals("Alice", dto.getFirstName()),
        () -> assertEquals("Tan", dto.getLastName()),
        () -> assertEquals(Currency.getInstance("MYR"), dto.getCurrency()));
  }

  @ParameterizedTest
  @MethodSource("invalidRegisterBodies")
  void register_ShouldReturn400ForEveryInvalidField(
      Map<String, Object> body, List<String> expectedFields) throws Exception {
    MockHttpServletResponse response = performPost(AUTH_ENDPOINT + REGISTER_SUFFIX, body);

    assertValidationFields(response, expectedFields);
    verifyNoInteractions(authService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void register_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(authService.register(any(AuthDto.class))).thenThrow(failure);

    assertError(status, message, performPost(AUTH_ENDPOINT + REGISTER_SUFFIX, validRegisterBody()));
  }

  // ───────── POST /auth/login ─────────

  @Test
  void login_ShouldReturn200WithTheTokens() throws Exception {
    when(authService.login(any(AuthDto.class))).thenReturn(AUTH_RESPONSE);

    MockHttpServletResponse response = performPost(AUTH_ENDPOINT + LOGIN_SUFFIX, validLoginBody());

    assertStatus(HttpStatus.OK, response);
    assertJson(AUTH_RESPONSE_JSON, response);
  }

  @Test
  void login_ShouldPassOnlyTheCredentialsToTheService() throws Exception {
    when(authService.login(any(AuthDto.class))).thenReturn(AUTH_RESPONSE);

    performPost(AUTH_ENDPOINT + LOGIN_SUFFIX, validLoginBody());

    ArgumentCaptor<AuthDto> captor = ArgumentCaptor.forClass(AuthDto.class);
    verify(authService).login(captor.capture());
    AuthDto dto = captor.getValue();
    assertAll(
        () -> assertEquals("alice@example.com", dto.getEmail()),
        () -> assertEquals("s3cret-pass", dto.getPassword()),
        () -> assertNull(dto.getUsername()),
        () -> assertNull(dto.getCurrency()));
  }

  @ParameterizedTest
  @MethodSource("invalidLoginBodies")
  void login_ShouldReturn400ForEveryInvalidField(
      Map<String, Object> body, List<String> expectedFields) throws Exception {
    MockHttpServletResponse response = performPost(AUTH_ENDPOINT + LOGIN_SUFFIX, body);

    assertValidationFields(response, expectedFields);
    verifyNoInteractions(authService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void login_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(authService.login(any(AuthDto.class))).thenThrow(failure);

    assertError(status, message, performPost(AUTH_ENDPOINT + LOGIN_SUFFIX, validLoginBody()));
  }

  // ───────── POST /auth/refresh ─────────

  @Test
  void refresh_ShouldReturn200WithTheTokens() throws Exception {
    when(authService.refresh(any(AuthDto.class))).thenReturn(AUTH_RESPONSE);

    MockHttpServletResponse response =
        performPost(AUTH_ENDPOINT + REFRESH_SUFFIX, validRefreshBody());

    assertStatus(HttpStatus.OK, response);
    assertJson(AUTH_RESPONSE_JSON, response);
  }

  @Test
  void refresh_ShouldPassTheRefreshTokenToTheService() throws Exception {
    when(authService.refresh(any(AuthDto.class))).thenReturn(AUTH_RESPONSE);

    performPost(AUTH_ENDPOINT + REFRESH_SUFFIX, validRefreshBody());

    ArgumentCaptor<AuthDto> captor = ArgumentCaptor.forClass(AuthDto.class);
    verify(authService).refresh(captor.capture());
    assertEquals("refresh.token.value", captor.getValue().getRefreshToken());
  }

  @ParameterizedTest
  @MethodSource("invalidRefreshBodies")
  void refresh_ShouldReturn400WithoutARefreshToken(Map<String, Object> body) throws Exception {
    MockHttpServletResponse response = performPost(AUTH_ENDPOINT + REFRESH_SUFFIX, body);

    assertValidationFields(response, List.of("refresh_token"));
    verifyNoInteractions(authService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void refresh_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(authService.refresh(any(AuthDto.class))).thenThrow(failure);

    assertError(status, message, performPost(AUTH_ENDPOINT + REFRESH_SUFFIX, validRefreshBody()));
  }

  // ───────── bodies that cannot be read ─────────

  @ParameterizedTest
  @ValueSource(
      strings = {
        AUTH_ENDPOINT + REGISTER_SUFFIX,
        AUTH_ENDPOINT + LOGIN_SUFFIX,
        AUTH_ENDPOINT + REFRESH_SUFFIX
      })
  void everyEndpointRejectsAnUnknownField(String url) throws Exception {
    MockHttpServletResponse response = performPost(url, Map.of("unexpected_field", 1));

    assertError(HttpStatus.BAD_REQUEST, "Unrecognized field 'unexpected_field'", response);
    verifyNoInteractions(authService);
  }

  @ParameterizedTest
  @MethodSource("brokenBodiesForEveryEndpoint")
  void everyEndpointRejectsABodyThatIsNotJson(String url, String body) throws Exception {
    assertBadRequest(performPost(url, body));
    verifyNoInteractions(authService);
  }

  // ───────── helpers ─────────

  private static Map<String, Object> validRegisterBody() {
    return Map.of(
        "email", "alice@example.com",
        "password", "s3cret-pass",
        "username", "alice",
        "first_name", "Alice",
        "last_name", "Tan",
        "currency", "MYR");
  }

  private static Stream<Arguments> invalidRegisterBodies() {
    Map<String, Object> valid = validRegisterBody();
    return Stream.of(
        Arguments.of(
            Map.of(),
            List.of("email", "password", "username", "first_name", "last_name", "currency")),
        Arguments.of(with(valid, "email", "not-an-email"), List.of("email")),
        Arguments.of(with(valid, "email", ""), List.of("email")),
        Arguments.of(
            with(valid, "email", "a".repeat(64) + "@" + ("b".repeat(63) + ".").repeat(3) + "com"),
            List.of("email")),
        Arguments.of(with(valid, "password", "short"), List.of("password")),
        Arguments.of(with(valid, "password", "p".repeat(73)), List.of("password")),
        Arguments.of(with(valid, "username", "ab"), List.of("username")),
        Arguments.of(with(valid, "username", "u".repeat(51)), List.of("username")),
        Arguments.of(with(valid, "first_name", "  "), List.of("first_name")),
        Arguments.of(with(valid, "first_name", "f".repeat(101)), List.of("first_name")),
        Arguments.of(with(valid, "last_name", ""), List.of("last_name")),
        Arguments.of(with(valid, "last_name", "l".repeat(101)), List.of("last_name")),
        Arguments.of(with(valid, "currency", "myr"), List.of("currency")),
        Arguments.of(with(valid, "currency", "MYRR"), List.of("currency")),
        Arguments.of(with(valid, "currency", "RM"), List.of("currency")));
  }

  private static Map<String, Object> validLoginBody() {
    return Map.of("email", "alice@example.com", "password", "s3cret-pass");
  }

  private static Stream<Arguments> invalidLoginBodies() {
    Map<String, Object> valid = validLoginBody();
    return Stream.of(
        Arguments.of(Map.of(), List.of("email", "password")),
        Arguments.of(with(valid, "email", "not-an-email"), List.of("email")),
        Arguments.of(without(valid, "email"), List.of("email")),
        Arguments.of(with(valid, "password", "short"), List.of("password")),
        Arguments.of(with(valid, "password", "p".repeat(73)), List.of("password")),
        Arguments.of(without(valid, "password"), List.of("password")));
  }

  private static Map<String, Object> validRefreshBody() {
    return Map.of("refresh_token", "refresh.token.value");
  }

  private static Stream<Map<String, Object>> invalidRefreshBodies() {
    return Stream.of(Map.of(), Map.of("refresh_token", ""), Map.of("refresh_token", "   "));
  }

  private static Stream<Arguments> brokenBodiesForEveryEndpoint() {
    return Stream.of(
            AUTH_ENDPOINT + REGISTER_SUFFIX,
            AUTH_ENDPOINT + LOGIN_SUFFIX,
            AUTH_ENDPOINT + REFRESH_SUFFIX)
        .flatMap(url -> brokenBodies().map(body -> Arguments.of(url, body)));
  }
}
