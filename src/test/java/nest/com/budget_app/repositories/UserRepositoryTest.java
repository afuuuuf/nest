package nest.com.budget_app.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Currency;
import nest.com.budget_app.config.BaseTest;
import nest.com.budget_app.entities.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class UserRepositoryIntegrationTest extends BaseTest {

  @Autowired private UserRepository userRepository;

  @Test
  void savesUserAndFindsItByEmail() {
    User user = new User();
    user.setEmail("afif@example.com");
    user.setPasswordHash("hashed-password");
    user.setUsername("afif");
    user.setFirstName("Wan");
    user.setLastName("Afif");
    user.setCurrency(Currency.getInstance("MYR"));

    User saved = userRepository.saveAndFlush(user);

    assertThat(saved.getId()).isNotNull();
    assertThat(saved.getCreatedAt()).isNotNull();
    assertThat(userRepository.findByEmail("afif@example.com"))
        .isPresent()
        .get()
        .extracting(User::getId)
        .isEqualTo(saved.getId());
  }
}
