package nest.com.budget_app.repositories;

import static nest.com.budget_app.constants.TestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import nest.com.budget_app.configs.BaseTest;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.utils.MoneyUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class UserRepositoryTest extends BaseTest {

  @Autowired private UserRepository userRepository;

  @BeforeEach
  void setup() {
    userRepository.deleteAll();
  }

  @Test
  void savesUserAndFindsItByEmail() {
    User user = new User();
    user.setEmail(DUMMY_EMAIL);
    user.setPasswordHash(DUMMY_HASH_PASSWORD);
    user.setUsername(DUMMY_USERNAME);
    user.setFirstName(DUMMY_FIRST_NAME);
    user.setLastName(DUMMY_LAST_NAME);
    user.setCurrency(MoneyUtil.DEFAULT_CURRENCY);

    User saved = userRepository.saveAndFlush(user);

    assertAll(() -> {
      assertNotNull(saved.getId());
      assertNotNull(saved.getCreatedAt());
      assertThat(userRepository.findByEmail(DUMMY_EMAIL))
          .isPresent()
          .get()
          .extracting(User::getId)
          .isEqualTo(saved.getId());
    });
  }
}
