package nest.com.budget_app.services;

import static nest.com.budget_app.constants.TestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Currency;
import java.util.UUID;
import java.util.stream.Stream;
import nest.com.budget_app.controllers.dtos.responses.AuthResponse;
import nest.com.budget_app.dtos.AuthDto;
import nest.com.budget_app.dtos.TokenClaims;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.TokenType;
import nest.com.budget_app.exceptions.UnauthorizedException;
import nest.com.budget_app.exceptions.UnsupportedActionException;
import nest.com.budget_app.utils.MoneyUtil;
import nest.com.budget_app.utils.PasswordUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;

class AuthServiceTest extends BaseServiceTest {

  @Autowired private AuthService authService;

  @Autowired private JwtService jwtService;

  // ───────── register ─────────

  @Test
  void register_ShouldCreateUserAndReturnValidTokens() {
    AuthDto authDto = buildAuthDto();
    AuthResponse response = authService.register(authDto);
    User savedUser = getUserEntityByEmail(authDto.getEmail());

    assertAll(
        () -> assertNotNull(savedUser.getId()),
        () -> assertEquals(authDto.getEmail(), savedUser.getEmail()),
        () -> assertEquals(authDto.getUsername(), savedUser.getUsername()),
        () -> assertEquals(authDto.getFirstName(), savedUser.getFirstName()),
        () -> assertEquals(authDto.getLastName(), savedUser.getLastName()),
        () -> assertEquals(MoneyUtil.DEFAULT_CURRENCY, savedUser.getCurrency()),
        () -> assertNotEquals(authDto.getPassword(), savedUser.getPasswordHash()),
        () ->
            assertTrue(
                PasswordUtil.verifyPassword(authDto.getPassword(), savedUser.getPasswordHash())),
        () -> assertEquals("bearer", response.tokenType()));
    assertTokensBelongTo(response, savedUser);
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
  void register_ShouldThrowUnsupportedActionException_WhenEmailIsAlreadyRegistered() {
    AuthDto authDto = buildAuthDto();
    authService.register(authDto);
    assertThatThrownBy(() -> authService.register(authDto))
        .isInstanceOf(UnsupportedActionException.class)
        .hasMessage("Email already registered.");
    assertEquals(1, userRepository.count());
  }

  // ───────── login ─────────

  @Test
  void login_ShouldReturnAuthResponse_WhenCredentialsAreValid() {
    AuthDto authDto = buildAuthDto();
    authService.register(authDto);
    User savedUser = getUserEntityByEmail(authDto.getEmail());
    AuthResponse response = authService.login(authDto);
    assertNotNull(response);
    assertTokensBelongTo(response, savedUser);
  }

  @ParameterizedTest
  @MethodSource("loginFailureProvider")
  void login_ShouldThrowUnauthorizedException_WhenCredentialsAreInvalid(
      boolean existingUser, String password) {
    AuthDto authDto = buildAuthDto();
    if (existingUser) {
      userRepository.save(buildUser(authDto.getEmail(), "correct-password"));
    }
    authDto.setPassword(password);
    assertThatThrownBy(() -> authService.login(authDto))
        .isInstanceOf(UnauthorizedException.class)
        .hasMessage("Invalid email or password.");
  }

  // ───────── refresh ─────────

  @Test
  void refresh_ShouldReturnAuthResponse_WhenRefreshTokenIsValid() {
    AuthDto authDto = buildAuthDto();
    AuthResponse registrationResponse = authService.register(authDto);
    User savedUser = getUserEntityByEmail(authDto.getEmail());
    AuthDto refreshDto = new AuthDto();
    refreshDto.setRefreshToken(registrationResponse.refreshToken());

    AuthResponse response = authService.refresh(refreshDto);

    assertNotNull(response);
    assertTokensBelongTo(response, savedUser);
  }

  @ParameterizedTest
  @MethodSource("refreshFailureProvider")
  void refresh_ShouldThrowUnauthorizedException(
      TokenType tokenType, String expectedMessage, boolean existingUser) {
    UUID userId = existingUser ? saveUser().getId() : UUID.randomUUID();
    String token = jwtService.createToken(userId.toString(), tokenType);
    AuthDto authDto = new AuthDto();
    authDto.setRefreshToken(token);
    assertThatThrownBy(() -> authService.refresh(authDto))
        .isInstanceOf(UnauthorizedException.class)
        .hasMessage(expectedMessage);
  }

  @Test
  void refresh_ShouldThrowUnauthorizedException_WhenTokenIsMalformed() {
    AuthDto authDto = new AuthDto();
    authDto.setRefreshToken("invalid.jwt.token");
    assertThatThrownBy(() -> authService.refresh(authDto))
        .isInstanceOf(UnauthorizedException.class)
        .hasMessage("Invalid or expired token.");
  }

  // ───────── helpers ─────────

  private void assertTokensBelongTo(AuthResponse response, User user) {
    assertAll(
        () -> assertThat(response.accessToken()).isNotBlank(),
        () -> assertThat(response.refreshToken()).isNotBlank());

    TokenClaims accessClaims = jwtService.decodeToken(response.accessToken());
    TokenClaims refreshClaims = jwtService.decodeToken(response.refreshToken());
    assertAll(
        () -> assertEquals(user.getId().toString(), accessClaims.sub()),
        () -> assertEquals(TokenType.ACCESS.getValue(), accessClaims.type()),
        () -> assertEquals(user.getId().toString(), refreshClaims.sub()),
        () -> assertEquals(TokenType.REFRESH.getValue(), refreshClaims.type()));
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
