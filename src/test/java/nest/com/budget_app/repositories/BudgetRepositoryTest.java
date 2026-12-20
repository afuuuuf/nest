package nest.com.budget_app.repositories;

import static nest.com.budget_app.constants.TestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.Month;
import nest.com.budget_app.configs.BaseTest;
import nest.com.budget_app.entities.Budget;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.utils.MoneyUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BudgetRepositoryTest extends BaseTest {

  @Autowired private BudgetRepository budgetRepository;
  @Autowired private UserRepository userRepository;

  @BeforeEach
  void setup() {
    userRepository.deleteAll();
    budgetRepository.deleteAll();
  }

  @Test
  void persistsBudgetAndScopesLookupsToOwnerAndActiveRecords() {
    User owner = saveUser("budget-owner@example.com");
    User anotherUser = saveUser("another-owner@example.com");
    Budget budget = new Budget();
    budget.setUser(owner);
    budget.setAmount(150_00L);
    budget.setCategory(Category.GROCERIES);
    budget.setBudgetCycle(BudgetCycle.MONTHLY);
    budget.setCreatedMonth(Month.DECEMBER);
    budget.setYearCreated(2026);

    Budget saved = budgetRepository.saveAndFlush(budget);

    assertAll(() -> {
      assertTrue(
          budgetRepository
              .existsByCategoryAndCreatedMonthAndYearCreatedAndUser_IdAndDeletedAtIsNull(
                  Category.GROCERIES, Month.DECEMBER, 2026, owner.getId()));
      assertThat(
              budgetRepository.findByIdAndUser_IdAndDeletedAtIsNull(
                  saved.getId(), anotherUser.getId()))
          .isEmpty();
      assertThat(
              budgetRepository
                  .findByYearCreatedAndCreatedMonthAndUser_IdAndDeletedAtIsNullOrderByCreatedAtAsc(
                      2026, Month.DECEMBER, owner.getId()))
          .extracting(Budget::getId)
          .containsExactly(saved.getId());
    });
    saved.setDeletedAt(Instant.now());
    budgetRepository.saveAndFlush(saved);
    assertThat(budgetRepository.findByIdAndUser_IdAndDeletedAtIsNull(saved.getId(), owner.getId()))
        .isEmpty();
  }

  private User saveUser(String email) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(DUMMY_HASH_PASSWORD);
    user.setUsername(email.substring(0, email.indexOf('@')));
    user.setFirstName(DUMMY_FIRST_NAME);
    user.setLastName(DUMMY_LAST_NAME);
    user.setCurrency(MoneyUtil.DEFAULT_CURRENCY);
    return userRepository.saveAndFlush(user);
  }
}
