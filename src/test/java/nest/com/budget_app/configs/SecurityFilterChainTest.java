package nest.com.budget_app.configs;

import static nest.com.budget_app.constants.TestConstants.BEARER_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.Filter;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import nest.com.budget_app.dtos.TokenClaims;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.exceptions.UnauthorizedException;
import nest.com.budget_app.repositories.UserRepository;
import nest.com.budget_app.security.JwtAuthenticationFilter;
import nest.com.budget_app.services.JwtService;
import nest.com.budget_app.utils.JsonUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

/**
 * Runs real requests through the {@link SecurityConfig} filter chain, with the JWT service and the
 * user repository mocked. It uses a small web context, so there is no database and no container.
 */
@SpringJUnitWebConfig(classes = {SecurityConfig.class, SecurityFilterChainTest.TestWebConfig.class})
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:5173")
class SecurityFilterChainTest {

  private static final UUID USER_ID = UUID.randomUUID();
  private static final String ALLOWED_ORIGIN = "http://localhost:5173";
  private static final String BLOCKED_ORIGIN = "https://evil.example";

  @MockitoBean private JwtService jwtService;
  @MockitoBean private UserRepository userRepository;

  @Autowired private WebApplicationContext context;

  @Autowired
  @Qualifier("springSecurityFilterChain")
  private Filter springSecurityFilterChain;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.webAppContextSetup(context).addFilters(springSecurityFilterChain).build();
  }

  // ───────── authorization rules ─────────

  @Test
  void authenticationEndpointsAreOpenWithoutAToken() throws Exception {
    MvcResult result = mockMvc.perform(get("/auth/ping")).andReturn();

    assertAll(
        () -> assertEquals(HttpStatus.OK.value(), result.getResponse().getStatus()),
        () -> assertEquals("pong", result.getResponse().getContentAsString()));
  }

  @Test
  void csrfTokensAreNotRequired() throws Exception {
    MvcResult result = mockMvc.perform(post("/auth/echo")).andReturn();

    assertEquals(HttpStatus.OK.value(), result.getResponse().getStatus());
  }

  @Test
  void everythingElseIsRejectedWithoutAToken() throws Exception {
    MvcResult result = mockMvc.perform(get("/transactions")).andReturn();

    // Unauthenticated requests are turned away before they reach the controller.
    assertThat(result.getResponse().getStatus())
        .isIn(HttpStatus.UNAUTHORIZED.value(), HttpStatus.FORBIDDEN.value());
    verifyNoInteractions(userRepository);
  }

  @Test
  void everythingElseIsOpenToAValidAccessTokenAndNoSessionIsCreated() throws Exception {
    User user = new User();
    user.setId(USER_ID);
    user.setEmail("alice@example.com");
    when(jwtService.decodeToken("good-token")).thenReturn(claimsOfType("access"));
    when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

    MvcResult result =
        mockMvc
            .perform(
                get("/transactions")
                    .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + "good-token"))
            .andReturn();

    assertAll(
        () -> assertEquals(HttpStatus.OK.value(), result.getResponse().getStatus()),
        () -> assertEquals("alice@example.com", result.getResponse().getContentAsString()),
        () -> assertNull(result.getRequest().getSession(false)));
  }

  @Test
  void anInvalidTokenIsAnswered401ByTheJwtFilter() throws Exception {
    when(jwtService.decodeToken("bad-token"))
        .thenThrow(new UnauthorizedException("Invalid or expired token."));

    MvcResult result =
        mockMvc
            .perform(
                get("/transactions").header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + "bad-token"))
            .andReturn();

    assertAll(
        () -> assertEquals(HttpStatus.UNAUTHORIZED.value(), result.getResponse().getStatus()),
        () ->
            assertEquals(
                "{\"message\":\"Invalid or expired token.\"}",
                result.getResponse().getContentAsString()),
        () ->
            assertThat(result.getResponse().getContentType())
                .startsWith(MediaType.APPLICATION_JSON_VALUE));
  }

  @Test
  void aRefreshTokenCannotBeUsedToCallTheApi() throws Exception {
    when(jwtService.decodeToken("refresh-token")).thenReturn(claimsOfType("refresh"));

    MvcResult result =
        mockMvc
            .perform(
                get("/transactions")
                    .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + "refresh-token"))
            .andReturn();

    assertAll(
        () -> assertEquals(HttpStatus.UNAUTHORIZED.value(), result.getResponse().getStatus()),
        () ->
            assertEquals(
                "{\"message\":\"Access token required.\"}",
                result.getResponse().getContentAsString()));
    verifyNoInteractions(userRepository);
  }

  // ───────── CORS ─────────

  @Test
  void aPreflightFromTheFrontendIsAnsweredBeforeAuthentication() throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                options("/transactions")
                    .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.DELETE.name())
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, HttpHeaders.AUTHORIZATION))
            .andReturn();

    var response = result.getResponse();
    assertAll(
        () -> assertEquals(HttpStatus.OK.value(), response.getStatus()),
        () ->
            assertEquals(
                ALLOWED_ORIGIN, response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)),
        () ->
            assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS))
                .contains(
                    HttpMethod.GET.name(),
                    HttpMethod.POST.name(),
                    HttpMethod.PUT.name(),
                    HttpMethod.DELETE.name(),
                    HttpMethod.OPTIONS.name()),
        () ->
            assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS))
                .contains(HttpHeaders.AUTHORIZATION),
        () -> assertEquals("3600", response.getHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE)));
    verifyNoInteractions(jwtService);
  }

  @Test
  void aPreflightFromAnotherOriginIsRefused() throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                options("/transactions")
                    .header(HttpHeaders.ORIGIN, BLOCKED_ORIGIN)
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.GET.name()))
            .andReturn();

    assertAll(
        () -> assertEquals(HttpStatus.FORBIDDEN.value(), result.getResponse().getStatus()),
        () -> assertNull(result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)));
  }

  @Test
  void aPreflightForAMethodThatIsNotAllowedIsRefused() throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                options("/transactions")
                    .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.PATCH.name()))
            .andReturn();

    assertEquals(HttpStatus.FORBIDDEN.value(), result.getResponse().getStatus());
  }

  @Test
  void aRequestFromTheFrontendGetsTheCorsHeader() throws Exception {
    MvcResult result =
        mockMvc.perform(get("/auth/ping").header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)).andReturn();

    assertAll(
        () -> assertEquals(HttpStatus.OK.value(), result.getResponse().getStatus()),
        () ->
            assertEquals(
                ALLOWED_ORIGIN,
                result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)));
  }

  // ───────── helpers ─────────

  private TokenClaims claimsOfType(String type) {
    Instant now = Instant.now();
    return new TokenClaims(USER_ID.toString(), type, now, now.plusSeconds(60));
  }

  @Configuration
  @EnableWebMvc
  static class TestWebConfig {

    @Bean
    JwtAuthenticationFilter jwtAuthenticationFilter(
        JwtService jwtService, UserRepository userRepository) {
      return new JwtAuthenticationFilter(jwtService, userRepository, JsonUtil.getMapper());
    }

    @Bean
    TestController testController() {
      return new TestController();
    }
  }

  @RestController
  static class TestController {

    @GetMapping("/auth/ping")
    String ping() {
      return "pong";
    }

    @PostMapping("/auth/echo")
    String echo() {
      return "echo";
    }

    @GetMapping("/transactions")
    String transactions(Authentication authentication) {
      return ((User) authentication.getPrincipal()).getEmail();
    }
  }
}
