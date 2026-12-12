package nest.com.budget_app.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Month;
import java.util.Currency;
import nest.com.budget_app.config.BaseTest;
import nest.com.budget_app.entities.Budget;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.utils.DateUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BudgetRepositoryIntegrationTest extends BaseTest {

  @Autowired private BudgetRepository budgetRepository;
  @Autowired private UserRepository userRepository;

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

    assertThat(
            budgetRepository
                .existsByCategoryAndCreatedMonthAndYearCreatedAndUser_IdAndDeletedAtIsNull(
                    Category.GROCERIES, Month.DECEMBER, 2026, owner.getId()))
        .isTrue();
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

    saved.setDeletedAt(DateUtil.getCurrentTime().toLocalDateTime());
    budgetRepository.saveAndFlush(saved);
    assertThat(budgetRepository.findByIdAndUser_IdAndDeletedAtIsNull(saved.getId(), owner.getId()))
        .isEmpty();
  }

  private User saveUser(String email) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash("hashed-password");
    user.setUsername(email.substring(0, email.indexOf('@')));
    user.setFirstName("Test");
    user.setLastName("User");
    user.setCurrency(Currency.getInstance("MYR"));
    return userRepository.saveAndFlush(user);
  }
}
