package nest.com.budget_app.repositories;

import static nest.com.budget_app.constants.TestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import nest.com.budget_app.configs.BaseTest;
import nest.com.budget_app.constants.DateConstants;
import nest.com.budget_app.entities.SavingsContribution;
import nest.com.budget_app.entities.SavingsGoal;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.SavingGoalStatus;
import nest.com.budget_app.utils.MoneyUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SavingsRepositoryTest extends BaseTest {

  private static final int FIFTEENTH_DAY_OF_THE_MONTH = 15;
  private static final int JANUARY = Month.JANUARY.getValue();
  private static final int DECEMBER = Month.DECEMBER.getValue();

  @Autowired private SavingsGoalRepository savingsGoalRepository;
  @Autowired private SavingsContributionRepository contributionRepository;
  @Autowired private UserRepository userRepository;

  @BeforeEach
  void setup() {
    userRepository.deleteAll();
  }

  @Test
  void getSavingsGoalEntityForDeletedAtNull() {
    User user = createUserEntity(DUMMY_EMAIL);
    SavingsGoal activeGoal = createSavingsGoalEntity(user, "Emergency fund", 100_000L);
    SavingsGoal deletedGoal = createSavingsGoalEntity(user, "Old holiday", 50_000L);
    deletedGoal.setDeletedAt(Instant.now());
    savingsGoalRepository.saveAndFlush(deletedGoal);
    assertAll(() -> {
      assertThat(
              savingsGoalRepository.findByIdAndUser_IdAndDeletedAtIsNull(
                  activeGoal.getId(), user.getId()))
          .isNotEmpty();
      assertThat(
              savingsGoalRepository.findByIdAndUser_IdAndDeletedAtIsNull(
                  deletedGoal.getId(), user.getId()))
          .isEmpty();
      assertThat(
              savingsGoalRepository.findByUser_IdAndDeletedAtIsNullOrderByCreatedAtDesc(
                  user.getId()))
          .isNotEmpty();
    });
  }

  @Test
  void sumsContributionsForUserAndDateRangeAndExcludesDeletedGoals() {
    User user = createUserEntity(DUMMY_EMAIL);
    SavingsGoal activeGoal = createSavingsGoalEntity(user, "Emergency fund", 100_000L);
    SavingsGoal deletedGoal = createSavingsGoalEntity(user, "Old holiday", 50_000L);

    createSavingsContributionEntity(
        user,
        activeGoal,
        5_000L,
        LocalDate.of(2026, DECEMBER, DateConstants.FIRST_DAY_OF_THE_MONTH));
    createSavingsContributionEntity(
        user,
        activeGoal,
        2_500L,
        LocalDate.of(2027, JANUARY, DateConstants.FIRST_DAY_OF_THE_MONTH));
    createSavingsContributionEntity(
        user, deletedGoal, 9_000L, LocalDate.of(2026, DECEMBER, FIFTEENTH_DAY_OF_THE_MONTH));
    deletedGoal.setDeletedAt(Instant.now());
    savingsGoalRepository.saveAndFlush(deletedGoal);
    assertAll(() -> {
      assertEquals(
          contributionRepository.sumAmountByUserAndPeriod(
              user.getId(),
              LocalDate.of(2026, DECEMBER, DateConstants.FIRST_DAY_OF_THE_MONTH),
              LocalDate.of(2027, JANUARY, DateConstants.FIRST_DAY_OF_THE_MONTH)),
          5_000L);
      assertEquals(contributionRepository.sumAmountByUser(user.getId()), 7_500L);
      assertEquals(savingsGoalRepository.countByUser_IdAndDeletedAtIsNull(user.getId()), 1);
      assertEquals(savingsGoalRepository.sumTargetByUser(user.getId()), 100_000L);
    });
  }

  private SavingsGoal createSavingsGoalEntity(User user, String name, long target) {
    SavingsGoal goal = new SavingsGoal();
    goal.setUser(user);
    goal.setName(name);
    goal.setTargetAmount(target);
    goal.setStatus(SavingGoalStatus.ACTIVE);
    return savingsGoalRepository.saveAndFlush(goal);
  }

  private void createSavingsContributionEntity(
      User user, SavingsGoal goal, long amount, LocalDate date) {
    SavingsContribution contribution = new SavingsContribution();
    contribution.setUser(user);
    contribution.setGoal(goal);
    contribution.setAmount(amount);
    contribution.setContributedAt(date);
    contributionRepository.saveAndFlush(contribution);
  }

  private User createUserEntity(String email) {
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
