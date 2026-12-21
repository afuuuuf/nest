package nest.com.budget_app.configs;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.stream.Stream;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtConfigTest {

  // HS256 needs at least 256 bits (32 bytes), HS384 384 bits and HS512 512 bits (64 bytes).
  private static final String SHORT_SECRET = "abcdefghijklmnopqrstuvwxyz0123456789";
  private static final String LONG_SECRET =
      "0123456789abcdefghijklmnopqrstuvwxyz0123456789abcdefghijklmnopqrstuvwxyz";

  private final JwtConfig config = new JwtConfig();

  // ───────── algorithm ─────────

  @ParameterizedTest
  @CsvSource({"HS256, HS256", "HS384, HS384", "HS512, HS512"})
  void jwtAlgorithm_ShouldReadTheMacAlgorithmByName(String name, MacAlgorithm expected) {
    assertEquals(expected, config.jwtAlgorithm(name));
  }

  @ParameterizedTest
  @ValueSource(strings = {"HS999", "RS256", "hs256", "none", ""})
  void jwtAlgorithm_ShouldRejectAnythingThatIsNotAMacAlgorithm(String name) {
    assertThrows(IllegalArgumentException.class, () -> config.jwtAlgorithm(name));
  }

  // ───────── key ─────────

  @ParameterizedTest
  @CsvSource({"HS256, HmacSHA256", "HS384, HmacSHA384", "HS512, HmacSHA512"})
  void jwtKey_ShouldUseTheHmacAlgorithmMatchingTheJwtAlgorithm(
      String jwtAlgorithm, String expectedKeyAlgorithm) {
    SecretKey key = config.jwtKey(LONG_SECRET, jwtAlgorithm);

    assertAll(
        () -> assertEquals(expectedKeyAlgorithm, key.getAlgorithm()),
        () -> assertEquals("RAW", key.getFormat()));
  }

  @Test
  void jwtKey_ShouldUseTheUtf8BytesOfTheSecret() {
    String secret = "päss-wörd-ünïcode-secret-key-1234567890";

    SecretKey key = config.jwtKey(secret, "HS256");

    assertArrayEquals(secret.getBytes(StandardCharsets.UTF_8), key.getEncoded());
  }

  @Test
  void jwtKey_ShouldRejectAnEmptySecret() {
    assertThrows(IllegalArgumentException.class, () -> config.jwtKey("", "HS256"));
  }

  // ───────── encoder and decoder ─────────

  static Stream<Arguments> algorithmsAndSecrets() {
    return Stream.of(
        Arguments.of("HS256", MacAlgorithm.HS256, SHORT_SECRET),
        Arguments.of("HS384", MacAlgorithm.HS384, LONG_SECRET),
        Arguments.of("HS512", MacAlgorithm.HS512, LONG_SECRET));
  }

  @ParameterizedTest
  @MethodSource("algorithmsAndSecrets")
  void encoderAndDecoder_ShouldRoundTripATokenForEachAlgorithm(
      String algorithmName, MacAlgorithm algorithm, String secret) {
    SecretKey key = config.jwtKey(secret, algorithmName);
    JwtEncoder encoder = config.jwtEncoder(key);
    JwtDecoder decoder = config.jwtDecoder(key, algorithmName);
    Instant expiresAt = Instant.now().plus(30, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.SECONDS);

    Jwt jwt = decoder.decode(encode(encoder, algorithm, expiresAt));

    assertAll(
        () -> assertEquals("user-1", jwt.getSubject()),
        () -> assertEquals("access", jwt.getClaimAsString("type")),
        () -> assertEquals(expiresAt, jwt.getExpiresAt()),
        () -> assertEquals(algorithmName, jwt.getHeaders().get("alg")));
  }

  @Test
  void jwtDecoder_ShouldRejectATokenSignedWithAnotherSecret() {
    JwtEncoder encoder = config.jwtEncoder(config.jwtKey(SHORT_SECRET, "HS256"));
    JwtDecoder decoder = config.jwtDecoder(config.jwtKey(SHORT_SECRET + "x", "HS256"), "HS256");
    String token = encode(encoder, MacAlgorithm.HS256, Instant.now().plusSeconds(600));

    assertThrows(JwtException.class, () -> decoder.decode(token));
  }

  @Test
  void jwtDecoder_ShouldRejectATokenSignedWithAnotherAlgorithm() {
    JwtEncoder encoder = config.jwtEncoder(config.jwtKey(LONG_SECRET, "HS256"));
    JwtDecoder decoder = config.jwtDecoder(config.jwtKey(LONG_SECRET, "HS512"), "HS512");
    String token = encode(encoder, MacAlgorithm.HS256, Instant.now().plusSeconds(600));

    assertThrows(JwtException.class, () -> decoder.decode(token));
  }

  @Test
  void jwtDecoder_ShouldRejectAnExpiredToken() {
    SecretKey key = config.jwtKey(SHORT_SECRET, "HS256");
    JwtEncoder encoder = config.jwtEncoder(key);
    JwtDecoder decoder = config.jwtDecoder(key, "HS256");
    String token = encode(encoder, MacAlgorithm.HS256, Instant.now().minus(2, ChronoUnit.HOURS));

    assertThrows(JwtException.class, () -> decoder.decode(token));
  }

  @Test
  void jwtDecoder_ShouldRejectAnUnknownAlgorithm() {
    SecretKey key = config.jwtKey(SHORT_SECRET, "HS256");

    assertThrows(IllegalArgumentException.class, () -> config.jwtDecoder(key, "HS999"));
  }

  private String encode(JwtEncoder encoder, MacAlgorithm algorithm, Instant expiresAt) {
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject("user-1")
            .claim("type", "access")
            .issuedAt(expiresAt.minus(1, ChronoUnit.HOURS))
            .expiresAt(expiresAt)
            .build();
    return encoder
        .encode(JwtEncoderParameters.from(JwsHeader.with(algorithm).build(), claims))
        .getTokenValue();
  }
}
