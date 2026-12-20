package nest.com.budget_app.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;
import nest.com.budget_app.configs.BaseTest;
import nest.com.budget_app.dtos.TokenClaims;
import nest.com.budget_app.enums.TokenType;
import nest.com.budget_app.exceptions.UnauthorizedException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtServiceTest extends BaseTest {

  private static final String SUBJECT = "test-user-id";
  private static final String INVALID_TOKEN_MESSAGE = "Invalid or expired token.";
  private static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofMinutes(30);
  private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(30);
  // Longer than the decoder's default 60 second clock skew, so the token is clearly expired.
  private static final Duration LONG_AGO = Duration.ofHours(2);
  private static final String ANOTHER_SECRET = "a-completely-different-secret-key-0123456789";

  @Autowired private JwtService jwtService;
  @Autowired private JwtEncoder jwtEncoder;
  @Autowired private MacAlgorithm algorithm;

  @Test
  void createToken_ShouldGenerateValidAccessToken() {
    String token = jwtService.createToken(SUBJECT, TokenType.ACCESS);
    assertThat(token).isNotBlank();
    TokenClaims claims = jwtService.decodeToken(token);
    assertAll(
        () -> assertEquals(SUBJECT, claims.sub()),
        () -> assertEquals(TokenType.ACCESS.getValue(), claims.type()),
        () -> assertEquals(ACCESS_TOKEN_LIFETIME, Duration.between(claims.iat(), claims.exp())));
  }

  @Test
  void createToken_ShouldGenerateValidRefreshToken() {
    String token = jwtService.createToken(SUBJECT, TokenType.REFRESH);
    assertThat(token).isNotBlank();
    TokenClaims claims = jwtService.decodeToken(token);
    assertAll(
        () -> assertEquals(SUBJECT, claims.sub()),
        () -> assertEquals(TokenType.REFRESH.getValue(), claims.type()),
        () -> assertEquals(REFRESH_TOKEN_LIFETIME, Duration.between(claims.iat(), claims.exp())));
  }

  @Test
  void decodeToken_ShouldReturnCorrectClaims() {
    String token = jwtService.createToken(SUBJECT, TokenType.ACCESS);
    TokenClaims claims = jwtService.decodeToken(token);

    assertAll(
        () -> assertNotNull(claims),
        () -> assertEquals(SUBJECT, claims.sub()),
        () -> assertEquals(TokenType.ACCESS.getValue(), claims.type()),
        () -> assertNotNull(claims.iat()),
        () -> assertNotNull(claims.exp()));
  }

  @Test
  void decodeToken_ShouldThrowUnauthorizedException_WhenTokenIsMalformed() {
    assertThatThrownBy(() -> jwtService.decodeToken("invalid.jwt.token"))
        .isInstanceOf(UnauthorizedException.class)
        .hasMessage(INVALID_TOKEN_MESSAGE);
  }

  @Test
  void decodeToken_ShouldThrowUnauthorizedException_WhenTokenIsExpired() {
    Instant issuedAt = Instant.now().minus(LONG_AGO.multipliedBy(2));
    Instant expiredAt = Instant.now().minus(LONG_AGO);
    String expiredToken = encode(jwtEncoder, issuedAt, expiredAt);

    assertThatThrownBy(() -> jwtService.decodeToken(expiredToken))
        .isInstanceOf(UnauthorizedException.class)
        .hasMessage(INVALID_TOKEN_MESSAGE);
  }

  @Test
  void decodeToken_ShouldThrowUnauthorizedException_WhenTokenWasSignedWithAnotherKey() {
    JwtEncoder foreignEncoder =
        new NimbusJwtEncoder(
            new ImmutableSecret<>(
                new SecretKeySpec(ANOTHER_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
    Instant now = Instant.now();
    String forgedToken = encode(foreignEncoder, now, now.plus(ACCESS_TOKEN_LIFETIME));

    assertThatThrownBy(() -> jwtService.decodeToken(forgedToken))
        .isInstanceOf(UnauthorizedException.class)
        .hasMessage(INVALID_TOKEN_MESSAGE);
  }

  private String encode(JwtEncoder encoder, Instant issuedAt, Instant expiresAt) {
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject(SUBJECT)
            .claim("type", TokenType.ACCESS.getValue())
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .build();
    return encoder
        .encode(JwtEncoderParameters.from(JwsHeader.with(algorithm).build(), claims))
        .getTokenValue();
  }
}
