package nest.com.budget_app.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Currency;
import nest.com.budget_app.config.BaseTest;
import nest.com.budget_app.entities.SavingsContribution;
import nest.com.budget_app.entities.SavingsGoal;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.SavingGoalStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SavingsRepositoryIntegrationTest extends BaseTest {

  @Autowired private SavingsGoalRepository savingsGoalRepository;
  @Autowired private SavingsContributionRepository contributionRepository;
  @Autowired private UserRepository userRepository;

  @Test
  void sumsContributionsForUserAndDateRangeAndExcludesDeletedGoals() {
    User user = saveUser("savings-owner@example.com");
    SavingsGoal activeGoal = saveGoal(user, "Emergency fund", 100_000L);
    SavingsGoal deletedGoal = saveGoal(user, "Old holiday", 50_000L);

    saveContribution(user, activeGoal, 5_000L, LocalDate.of(2026, 12, 1));
    saveContribution(user, activeGoal, 2_500L, LocalDate.of(2027, 1, 1));
    saveContribution(user, deletedGoal, 9_000L, LocalDate.of(2026, 12, 15));
    deletedGoal.setDeletedAt(java.time.Instant.now());
    savingsGoalRepository.saveAndFlush(deletedGoal);

    assertThat(
            contributionRepository.sumAmountByUserAndPeriod(
                user.getId(), LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1)))
        .isEqualTo(5_000L);
    assertThat(contributionRepository.sumAmountByUser(user.getId())).isEqualTo(7_500L);
    assertThat(savingsGoalRepository.countByUser_IdAndDeletedAtIsNull(user.getId())).isEqualTo(1);
    assertThat(savingsGoalRepository.sumTargetByUser(user.getId())).isEqualTo(100_000L);
  }

  private SavingsGoal saveGoal(User user, String name, long target) {
    SavingsGoal goal = new SavingsGoal();
    goal.setUser(user);
    goal.setName(name);
    goal.setTargetAmount(target);
    goal.setStatus(SavingGoalStatus.ACTIVE);
    return savingsGoalRepository.saveAndFlush(goal);
  }

  private void saveContribution(User user, SavingsGoal goal, long amount, LocalDate date) {
    SavingsContribution contribution = new SavingsContribution();
    contribution.setUser(user);
    contribution.setGoal(goal);
    contribution.setAmount(amount);
    contribution.setContributedAt(date);
    contributionRepository.saveAndFlush(contribution);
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
