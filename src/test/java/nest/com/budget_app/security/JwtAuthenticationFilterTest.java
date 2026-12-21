package nest.com.budget_app.security;

import static nest.com.budget_app.constants.TestConstants.BEARER_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import nest.com.budget_app.dtos.TokenClaims;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.exceptions.ApiError;
import nest.com.budget_app.exceptions.UnauthorizedException;
import nest.com.budget_app.repositories.UserRepository;
import nest.com.budget_app.services.JwtService;
import nest.com.budget_app.utils.JsonUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

  private static final UUID USER_ID = UUID.randomUUID();
  private static final String TOKEN = "header.payload.signature";
  private static final String INVALID_TOKEN_MESSAGE = "Invalid or expired token.";

  @Mock private JwtService jwtService;
  @Mock private UserRepository userRepository;
  @Mock private FilterChain filterChain;

  private JwtAuthenticationFilter filter;
  private MockHttpServletRequest request;
  private MockHttpServletResponse response;

  @BeforeEach
  void setUp() {
    filter = new JwtAuthenticationFilter(jwtService, userRepository, JsonUtil.getMapper());
    request = new MockHttpServletRequest(HttpMethod.GET.name(), "/transactions");
    request.setServletPath("/transactions");
    response = new MockHttpServletResponse();
    SecurityContextHolder.clearContext();
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  // ───────── requests that are not ours to authenticate ─────────

  @Test
  void aRequestWithoutAnAuthorizationHeaderPassesStraightThrough() throws Exception {
    filter.doFilter(request, response, filterChain);

    assertPassedThroughUntouched();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"Basic dXNlcjpwYXNz", "bearer lowercase-scheme", "Bearer", "Token abc", ""})
  void aRequestWithoutABearerAuthorizationHeaderPassesStraightThrough(String header)
      throws Exception {
    request.addHeader(HttpHeaders.AUTHORIZATION, header);

    filter.doFilter(request, response, filterChain);

    assertPassedThroughUntouched();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"/auth/login", "/auth/register", "/auth/refresh", "/auth/some/nested/path"})
  void authenticationEndpointsAreNeverFiltered(String path) throws Exception {
    request.setServletPath(path);
    request.addHeader(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + "not-even-a-real-token");

    filter.doFilter(request, response, filterChain);

    assertPassedThroughUntouched();
  }

  @ParameterizedTest
  @ValueSource(strings = {"/auth/login", "/auth/refresh", "/auth/a/b"})
  void shouldNotFilter_ShouldBeTrueForAuthenticationEndpoints(String path) {
    request.setServletPath(path);

    assertTrue(filter.shouldNotFilter(request));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/transactions", "/budgets", "/savings/goals", "/authors/1", "/x/auth/y"})
  void shouldNotFilter_ShouldBeFalseForEveryOtherEndpoint(String path) {
    request.setServletPath(path);

    assertThat(filter.shouldNotFilter(request)).isFalse();
  }

  // ───────── valid access token ─────────

  @Test
  void aValidAccessTokenAuthenticatesTheUserAndContinuesTheChain() throws Exception {
    User user = buildUser();
    request.addHeader(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + TOKEN);
    when(jwtService.decodeToken(TOKEN)).thenReturn(claimsOfType("access"));
    when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

    filter.doFilter(request, response, filterChain);

    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    assertAll(
        () -> assertThat(authentication).isNotNull(),
        () -> assertSame(user, authentication.getPrincipal()),
        () -> assertNull(authentication.getCredentials()),
        () -> assertTrue(authentication.isAuthenticated()),
        () ->
            assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_USER"),
        () -> assertEquals(HttpStatus.OK.value(), response.getStatus()),
        () -> assertThat(response.getContentAsString()).isEmpty());
    verify(filterChain).doFilter(request, response);
  }

  // ───────── rejected requests ─────────

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"refresh", "bearer"})
  void aTokenThatIsNotAnAccessTokenIsRejected(String type) throws Exception {
    request.addHeader(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + TOKEN);
    when(jwtService.decodeToken(TOKEN)).thenReturn(claimsOfType(type));

    filter.doFilter(request, response, filterChain);

    assertUnauthorized("Access token required.");
    verifyNoInteractions(userRepository);
  }

  @Test
  void anInvalidOrExpiredTokenIsRejectedWithTheReasonFromTheJwtService() throws Exception {
    request.addHeader(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + TOKEN);
    when(jwtService.decodeToken(TOKEN)).thenThrow(new UnauthorizedException(INVALID_TOKEN_MESSAGE));

    filter.doFilter(request, response, filterChain);

    assertUnauthorized(INVALID_TOKEN_MESSAGE);
    verifyNoInteractions(userRepository);
  }

  @Test
  void aBearerHeaderWithAnEmptyTokenIsRejected() throws Exception {
    request.addHeader(HttpHeaders.AUTHORIZATION, BEARER_PREFIX);
    when(jwtService.decodeToken("")).thenThrow(new UnauthorizedException(INVALID_TOKEN_MESSAGE));

    filter.doFilter(request, response, filterChain);

    assertUnauthorized(INVALID_TOKEN_MESSAGE);
  }

  @Test
  void aTokenOfAUserThatNoLongerExistsIsRejected() throws Exception {
    request.addHeader(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + TOKEN);
    when(jwtService.decodeToken(TOKEN)).thenReturn(claimsOfType("access"));
    when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

    filter.doFilter(request, response, filterChain);

    assertUnauthorized("User no longer exists.");
  }

  @Test
  void aRejectedRequestClearsAnyAuthenticationAlreadyInTheContext() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(new TestingAuthenticationToken("someone", "secret", "ROLE_USER"));
    request.addHeader(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + TOKEN);
    when(jwtService.decodeToken(TOKEN)).thenThrow(new UnauthorizedException(INVALID_TOKEN_MESSAGE));

    filter.doFilter(request, response, filterChain);

    assertUnauthorized(INVALID_TOKEN_MESSAGE);
  }

  // ───────── helpers ─────────

  private void assertPassedThroughUntouched() throws Exception {
    verify(filterChain).doFilter(request, response);
    verifyNoInteractions(jwtService, userRepository);
    assertAll(
        () -> assertNull(SecurityContextHolder.getContext().getAuthentication()),
        () -> assertEquals(HttpStatus.OK.value(), response.getStatus()),
        () -> assertThat(response.getContentAsString()).isEmpty());
  }

  private void assertUnauthorized(String message) {
    assertAll(
        () -> assertEquals(HttpStatus.UNAUTHORIZED.value(), response.getStatus()),
        () -> assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE),
        () -> assertEquals(StandardCharsets.UTF_8.name(), response.getCharacterEncoding()),
        () -> assertEquals(JsonUtil.toJson(new ApiError(message)), response.getContentAsString()),
        () -> assertNull(SecurityContextHolder.getContext().getAuthentication()));
    verifyNoInteractions(filterChain);
  }

  private TokenClaims claimsOfType(String type) {
    Instant now = Instant.now();
    return new TokenClaims(USER_ID.toString(), type, now, now.plusSeconds(60));
  }

  private User buildUser() {
    User user = new User();
    user.setId(USER_ID);
    user.setEmail("alice@example.com");
    return user;
  }
}
