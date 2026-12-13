package nest.com.budget_app.services;

import static nest.com.budget_app.constants.TestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Currency;
import java.util.UUID;
import java.util.stream.Stream;
import nest.com.budget_app.config.BaseTest;
import nest.com.budget_app.controllers.dtos.responses.AuthResponse;
import nest.com.budget_app.dtos.AuthDto;
import nest.com.budget_app.dtos.TokenClaims;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.TokenType;
import nest.com.budget_app.exceptions.UnauthorizedException;
import nest.com.budget_app.exceptions.UnsupportedActionException;
import nest.com.budget_app.repositories.UserRepository;
import nest.com.budget_app.utils.MoneyUtil;
import nest.com.budget_app.utils.PasswordUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;

class AuthServiceTest extends BaseTest {

  @Autowired private UserRepository userRepository;

  @Autowired private AuthService authService;

  @Autowired private JwtService jwtService;

  @BeforeEach
  void setUp() {
    userRepository.deleteAll();
  }

  @Test
  void register_ShouldCreateUserAndReturnValidTokens() {
    AuthDto authDto = buildAuthDto();
    AuthResponse response = authService.register(authDto);
    User savedUser = getUserEntityByEmail(authDto.getEmail());

    assertAll(() -> {
      assertThat(savedUser.getId()).isNotNull();
      assertEquals(authDto.getEmail(), savedUser.getEmail());
      assertEquals(authDto.getUsername(), savedUser.getUsername());
      assertEquals(authDto.getFirstName(), savedUser.getFirstName());
      assertEquals(authDto.getLastName(), savedUser.getLastName());
      assertEquals(MoneyUtil.DEFAULT_CURRENCY, savedUser.getCurrency());
      assertNotEquals(savedUser.getPasswordHash(), authDto.getPassword());
      assertTrue(PasswordUtil.verifyPassword(authDto.getPassword(), savedUser.getPasswordHash()));
      assertNotNull(response);
      assertThat(response.accessToken()).isNotBlank();
      assertThat(response.refreshToken()).isNotBlank();
    });

    TokenClaims accessClaims = jwtService.decodeToken(response.accessToken());
    assertAll(() -> {
      assertEquals(savedUser.getId().toString(), accessClaims.sub());
      assertEquals(TokenType.ACCESS.getValue(), accessClaims.type());
    });

    TokenClaims refreshClaims = jwtService.decodeToken(response.refreshToken());
    assertAll(() -> {
      assertEquals(savedUser.getId().toString(), refreshClaims.sub());
      assertEquals(TokenType.REFRESH.getValue(), refreshClaims.type());
    });
  }

  @Test
  void login_ShouldThrowUnsupportedActionException_WhenUserEmailIsRegistered() {
    AuthDto authDto = buildAuthDto();
    authService.register(authDto);
    assertThatThrownBy(() -> authService.register(authDto))
        .isInstanceOf(UnsupportedActionException.class)
        .hasMessage("Email already registered.");
  }

  @ParameterizedTest
  @MethodSource("currencyProvider")
  void register_ShouldSetCorrectCurrency(String inputCurrency, Currency expectedCurrency) {
    AuthDto authDto = buildAuthDto();
    authDto.setCurrency(inputCurrency == null ? null : Currency.getInstance(inputCurrency));
    authService.register(authDto);
    User savedUser = getUserEntityByEmail(authDto.getEmail());
    assertEquals(expectedCurrency, savedUser.getCurrency());
  }

  @Test
  void login_ShouldReturnAuthResponse_WhenCredentialsAreValid() {
    AuthDto authDto = buildAuthDto();
    authService.register(authDto);
    User savedUser = getUserEntityByEmail(authDto.getEmail());
    AuthResponse response = authService.login(authDto);
    assertAll(() -> {
      assertNotNull(response);
      assertThat(response.accessToken()).isNotBlank();
      assertThat(response.refreshToken()).isNotBlank();
    });

    TokenClaims accessClaims = jwtService.decodeToken(response.accessToken());
    TokenClaims refreshClaims = jwtService.decodeToken(response.refreshToken());

    assertAll(() -> {
      assertEquals(savedUser.getId().toString(), accessClaims.sub());
      assertEquals(TokenType.ACCESS.getValue(), accessClaims.type());
      assertEquals(savedUser.getId().toString(), refreshClaims.sub());
      assertEquals(TokenType.REFRESH.getValue(), refreshClaims.type());
    });
  }

  @ParameterizedTest
  @MethodSource("loginFailureProvider")
  void login_ShouldThrowUnauthorizedException_WhenCredentialsAreInvalid(
      boolean existingUser, String password) {
    AuthDto authDto = buildAuthDto();
    if (existingUser) {
      User user = buildUser(authDto.getEmail(), "correct-password");
      userRepository.save(user);
    }
    authDto.setPassword(password);
    assertThatThrownBy(() -> authService.login(authDto))
        .isInstanceOf(UnauthorizedException.class)
        .hasMessage("Invalid email or password.");
  }

  @Test
  void refresh_ShouldReturnAuthResponse_WhenRefreshTokenIsValid() {
    AuthDto authDto = buildAuthDto();
    AuthResponse registrationResponse = authService.register(authDto);
    User savedUser = userRepository.findByEmail(authDto.getEmail()).orElseThrow();
    AuthDto refreshDto = new AuthDto();
    refreshDto.setRefreshToken(registrationResponse.refreshToken());
    AuthResponse response = authService.refresh(refreshDto);
    assertAll(() -> {
      assertNotNull(response);
      assertThat(response.accessToken()).isNotBlank();
      assertThat(response.refreshToken()).isNotBlank();
    });

    TokenClaims accessClaims = jwtService.decodeToken(response.accessToken());
    TokenClaims refreshClaims = jwtService.decodeToken(response.refreshToken());
    assertAll(() -> {
      assertEquals(savedUser.getId().toString(), accessClaims.sub());
      assertEquals(TokenType.ACCESS.getValue(), accessClaims.type());
      assertEquals(savedUser.getId().toString(), refreshClaims.sub());
      assertEquals(TokenType.REFRESH.getValue(), refreshClaims.type());
    });
  }

  @ParameterizedTest
  @MethodSource("refreshFailureProvider")
  void refresh_ShouldThrowUnauthorizedException(
      TokenType tokenType, String expectedMessage, boolean existingUser) {
    UUID userId;
    if (existingUser) {
      User savedUser =
          userRepository.save(buildUser(UUID.randomUUID() + "@test.com", DUMMY_PASSWORD));
      userId = savedUser.getId();
    } else {
      userId = UUID.randomUUID();
    }
    String token = jwtService.createToken(userId.toString(), tokenType);
    AuthDto authDto = new AuthDto();
    authDto.setRefreshToken(token);
    assertThatThrownBy(() -> authService.refresh(authDto))
        .isInstanceOf(UnauthorizedException.class)
        .hasMessage(expectedMessage);
  }

  @Test
  void refresh_ShouldThrowUnauthorizedException_WhenTokenIsInvalid() {
    AuthDto authDto = new AuthDto();
    authDto.setRefreshToken("invalid.jwt.token");
    assertThatThrownBy(() -> authService.refresh(authDto))
        .isInstanceOf(UnauthorizedException.class)
        .hasMessage("Invalid or expired token.");
  }

  private AuthDto buildAuthDto() {
    AuthDto authDto = new AuthDto();
    authDto.setEmail(UUID.randomUUID() + "@test.com");
    authDto.setPassword(DUMMY_PASSWORD);
    authDto.setUsername(DUMMY_USERNAME);
    authDto.setFirstName(DUMMY_FIRST_NAME);
    authDto.setLastName(DUMMY_LAST_NAME);
    authDto.setCurrency(MoneyUtil.DEFAULT_CURRENCY);
    return authDto;
  }

  private User buildUser(String email, String password) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(PasswordUtil.hashPassword(password));
    user.setUsername(DUMMY_USERNAME);
    user.setFirstName(DUMMY_FIRST_NAME);
    user.setLastName(DUMMY_LAST_NAME);
    user.setCurrency(MoneyUtil.DEFAULT_CURRENCY);
    return user;
  }

  private User getUserEntityByEmail(String email) {
    return userRepository.findByEmail(email).orElseThrow();
  }

  private static Stream<Arguments> currencyProvider() {
    return Stream.of(
        Arguments.of("MYR", MoneyUtil.getCurrency("MYR")),
        Arguments.of("USD", MoneyUtil.getCurrency("USD")),
        Arguments.of(null, MoneyUtil.DEFAULT_CURRENCY));
  }

  private static Stream<Arguments> loginFailureProvider() {
    return Stream.of(Arguments.of(false, "correct-password"), Arguments.of(true, "wrong-password"));
  }

  private static Stream<Arguments> refreshFailureProvider() {
    return Stream.of(
        Arguments.of(TokenType.ACCESS, "Refresh token required", true),
        Arguments.of(TokenType.REFRESH, "User no longer exists", false));
  }
}
