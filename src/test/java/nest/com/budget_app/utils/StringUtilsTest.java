package nest.com.budget_app.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StringUtilsTest {

  @ParameterizedTest
  @CsvSource({
    "createdAt, created_at",
    "transactionFlow, transaction_flow",
    "firstNameLast, first_name_last",
    "PascalCase, pascal_case",
    "amount, amount",
    "ALREADY, already",
    "already_snake, already_snake",
    "UPPER_SNAKE, upper_snake"
  })
  void toSnakeCase_ShouldSeparateWordsWithUnderscoresAndLowercase(String input, String expected) {
    assertEquals(expected, StringUtils.toSnakeCase(input));
  }

  @Test
  void toSnakeCase_ShouldReturnAnEmptyStringForAnEmptyString() {
    assertEquals("", StringUtils.toSnakeCase(""));
  }
}
