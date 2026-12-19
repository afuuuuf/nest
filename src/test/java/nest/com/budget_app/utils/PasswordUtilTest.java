package nest.com.budget_app.utils;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PasswordUtilTest {

  @Test
  void hashPassword_ShouldGenerateDifferentHash() {
    String plainPassword = "password123";
    String hashedPassword = PasswordUtil.hashPassword(plainPassword);

    assertAll(
        () -> assertNotEquals(plainPassword, hashedPassword),
        () -> assertTrue(PasswordUtil.verifyPassword(plainPassword, hashedPassword)));
  }

  @Test
  void hashPassword_ShouldProduceABcryptHashWithCostTwelve() {
    String hashedPassword = PasswordUtil.hashPassword("password123");

    assertTrue(hashedPassword.startsWith("$2a$12$"));
  }

  @Test
  void hashPassword_ShouldSaltSoTheSamePasswordGivesDifferentHashes() {
    String first = PasswordUtil.hashPassword("password123");
    String second = PasswordUtil.hashPassword("password123");

    assertAll(
        () -> assertNotEquals(first, second),
        () -> assertTrue(PasswordUtil.verifyPassword("password123", first)),
        () -> assertTrue(PasswordUtil.verifyPassword("password123", second)));
  }

  @Test
  void verifyPassword_ShouldReturnFalse_WhenPasswordDoesNotMatch() {
    String hashedPassword = PasswordUtil.hashPassword("password123");
    boolean result = PasswordUtil.verifyPassword("wrongpassword", hashedPassword);
    assertFalse(result);
  }

  @Test
  void verifyPassword_ShouldBeCaseSensitive() {
    String hashedPassword = PasswordUtil.hashPassword("Password123");

    assertFalse(PasswordUtil.verifyPassword("password123", hashedPassword));
  }

  @Test
  void verifyPassword_ShouldReturnFalse_WhenStoredValueIsNotABcryptHash() {
    assertFalse(PasswordUtil.verifyPassword("password123", "password123"));
  }
}
