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
  void verifyPassword_ShouldReturnFalse_WhenPasswordDoesNotMatch() {
    String hashedPassword = PasswordUtil.hashPassword("password123");
    boolean result = PasswordUtil.verifyPassword("wrongpassword", hashedPassword);
    assertFalse(result);
  }
}
