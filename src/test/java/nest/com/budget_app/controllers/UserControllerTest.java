package nest.com.budget_app.controllers;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Currency;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;

class UserControllerTest extends BaseControllerTest {

  private static final String USER_INFO_ENDPOINT = "/user-info";

  @BeforeEach
  void setUp() {
    mockMvc = buildMockMvc(new UserController());
  }

  @Test
  void getUserInfo_ShouldReturn200WithTheSignedInUser() throws Exception {
    MockHttpServletResponse response = performGet(USER_INFO_ENDPOINT);

    assertStatus(HttpStatus.OK, response);
    assertJson(
        """
        {
          "id": "%s",
          "email": "alice@example.com",
          "username": "alice",
          "first_name": "Alice",
          "last_name": "Tan",
          "currency": "MYR"
        }
        """
            .formatted(USER_ID),
        response);
  }

  @Test
  void getUserInfo_ShouldNotExposeThePasswordHash() throws Exception {
    user.setPasswordHash("$2a$12$never-leaves-the-server");

    MockHttpServletResponse response = performGet(USER_INFO_ENDPOINT);

    assertStatus(HttpStatus.OK, response);
    assertFalse(bodyOf(response).contains("password"));
    assertFalse(bodyOf(response).contains("never-leaves-the-server"));
  }

  @ParameterizedTest
  @MethodSource("users")
  void getUserInfo_ShouldReturnEveryFieldOfWhoeverIsSignedIn(
      String email, String username, String firstName, String lastName, String currency)
      throws Exception {
    UUID id = UUID.randomUUID();
    user.setId(id);
    user.setEmail(email);
    user.setUsername(username);
    user.setFirstName(firstName);
    user.setLastName(lastName);
    user.setCurrency(Currency.getInstance(currency));

    MockHttpServletResponse response = performGet(USER_INFO_ENDPOINT);

    assertStatus(HttpStatus.OK, response);
    assertJson(
        """
        {"id":"%s","email":"%s","username":"%s","first_name":"%s","last_name":"%s","currency":"%s"}
        """
            .formatted(id, email, username, firstName, lastName, currency),
        response);
  }

  @Test
  void getUserInfo_ShouldOnlyAnswerGet() throws Exception {
    assertStatus(HttpStatus.METHOD_NOT_ALLOWED, performPost(USER_INFO_ENDPOINT, "{}"));
    assertStatus(HttpStatus.METHOD_NOT_ALLOWED, performDelete(USER_INFO_ENDPOINT));
  }

  private static Stream<Arguments> users() {
    return Stream.of(
        Arguments.of("bob@example.com", "bob", "Bob", "Lim", "SGD"),
        Arguments.of("chen@example.org", "chen88", "Chen", "Wei", "USD"),
        Arguments.of("nur@example.my", "nur", "Nur", "Aisyah", "MYR"));
  }
}
