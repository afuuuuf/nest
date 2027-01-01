package nest.com.budget_app.services;

import static nest.com.budget_app.enums.Category.FOOD;
import static nest.com.budget_app.enums.Category.SALARY;
import static nest.com.budget_app.enums.TransactionFlow.EXPENSE;
import static nest.com.budget_app.enums.TransactionFlow.INCOME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import nest.com.budget_app.dtos.ContributionResult;
import nest.com.budget_app.dtos.SavingsContributionDto;
import nest.com.budget_app.dtos.SavingsGoalsDto;
import nest.com.budget_app.dtos.SavingsSummary;
import nest.com.budget_app.entities.SavingsGoal;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.SavingGoalStatus;
import nest.com.budget_app.exceptions.NotFoundException;
import nest.com.budget_app.exceptions.UnsupportedActionException;
import nest.com.budget_app.utils.DateUtil;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SavingsServiceTest extends BaseServiceTest {

  private static final YearMonth MARCH = YearMonth.of(2026, 3);
  private static final String GOAL_NOT_FOUND = "Saving Goals Not Found";
  private static final String CONTRIBUTION_NOT_FOUND = "Saving Contribution Not Found";

  @Autowired private SavingsService savingsService;

  // ───────── creating goals ─────────

  @Test
  void createGoal_aNewGoalIsActiveWithNoProgress() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);

    SavingsGoalsDto goal = createGoal(alice, "Laptop", 50_000, null);

    assertAll(
        () -> assertNotNull(goal.getId()),
        () -> assertEquals(SavingGoalStatus.ACTIVE, goal.getStatus()),
        () -> assertThat(goal.getCurrentAmount()).isZero(),
        () -> assertEquals(50_000, goal.getRemainingAmount()),
        () -> assertEquals(0.0, goal.getPercentComplete()),
        () -> assertNull(goal.getMonthlyNeeded()),
        () -> assertNull(goal.getOnTrack()));
  }

  @Test
  void createGoal_aGoalLargerThanTheAvailableBalanceIsAllowed() {
    User alice = saveUser(ALICE_USER);
    SavingsGoalsDto goal = createGoal(alice, "Car", 1_000_000, null);
    assertAll(
        () -> assertNotNull(goal.getId()),
        () -> assertEquals(SavingGoalStatus.ACTIVE, goal.getStatus()));
  }

  // ───────── reading a goal ─────────

  @Test
  void getGoal_returnsTheProgressMadeSoFar() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    contribute(goal.getId(), alice, 2_500);

    SavingsGoalsDto found = savingsService.getSavingsGoals(goal.getId(), alice.getId());

    assertAll(
        () -> assertEquals("Laptop", found.getName()),
        () -> assertEquals(2_500, found.getCurrentAmount()),
        () -> assertEquals(7_500, found.getRemainingAmount()),
        () -> assertEquals(25.0, found.getPercentComplete()));
  }

  // ───────── creating contributions ─────────

  @Test
  void createContribution_isRecordedAndMovesTheProgress() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);

    ContributionResult result = contribute(goal.getId(), alice, 2_500);

    assertAll(
        () -> assertEquals(2_500L, result.contribution().getAmount()),
        () -> assertEquals(alice.getEmail(), result.contribution().getContributedBy()),
        () -> assertEquals(DateUtil.getTodayDate(), result.contribution().getContributedAt()),
        () -> assertEquals(goal.getId(), result.contribution().getGoalId()),
        () -> assertEquals(2_500, result.goal().getCurrentAmount()),
        () -> assertEquals(7_500, result.goal().getRemainingAmount()),
        () -> assertEquals(25.0, result.goal().getPercentComplete()),
        () -> assertEquals(SavingGoalStatus.ACTIVE, result.goal().getStatus()));
  }

  @Test
  void createContribution_reachingTheTargetCompletesTheGoalAndPersistsTheStatus() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    contribute(goal.getId(), alice, 6_000);

    ContributionResult result = contribute(goal.getId(), alice, 4_000);

    assertAll(
        () -> assertEquals(SavingGoalStatus.COMPLETED, result.goal().getStatus()),
        () -> assertThat(result.goal().getRemainingAmount()).isZero(),
        () -> assertEquals(100.0, result.goal().getPercentComplete()),
        () -> assertEquals(SavingGoalStatus.COMPLETED, getGoalStatus(goal.getId())));
  }

  @Test
  void contribute_aContributionCannotBeLargerThanTheAvailableBalance() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Car", 2_000_000, null);
    UUID goalId = goal.getId();

    assertThatThrownBy(() -> contribute(goalId, alice, 1_000_001))
        .isInstanceOf(UnsupportedActionException.class)
        .hasMessage("Insufficient available balance");
    assertEquals(0, savingsContributionRepository.count());
  }

  @Test
  void contribute_aContributionEqualToTheAvailableBalanceIsAllowed() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Car", 2_000_000, null);

    assertNotNull(contribute(goal.getId(), alice, 1_000_000).contribution().getId());
  }

  @Test
  void contribute_availableBalanceIsIncomeMinusExpensesMinusWhatIsAlreadySaved() {
    User alice = saveUser(ALICE_USER);
    saveTransaction(alice, INCOME, SALARY, 1_000_000);
    saveTransaction(alice, EXPENSE, FOOD, 300_000);
    SavingsGoalsDto goal = createGoal(alice, "Car", 900_000, null);
    UUID goalId = goal.getId();
    contribute(goalId, alice, 200_000);

    assertThatThrownBy(() -> contribute(goalId, alice, 500_001))
        .isInstanceOf(UnsupportedActionException.class)
        .hasMessage("Insufficient available balance");
    assertNotNull(contribute(goal.getId(), alice, 500_000).contribution().getId());
  }

  @Test
  void createContribution_aWithdrawalReopensACompletedGoal() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    contribute(goal.getId(), alice, 10_000);

    ContributionResult result = contribute(goal.getId(), alice, -1_000);

    assertAll(
        () -> assertEquals(SavingGoalStatus.ACTIVE, result.goal().getStatus()),
        () -> assertEquals(9_000, result.goal().getCurrentAmount()),
        () -> assertEquals(SavingGoalStatus.ACTIVE, getGoalStatus(goal.getId())));
  }

  @Test
  void createContribution_savingMoreThanTheTargetCapsThePercentageAtOneHundred() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);

    SavingsGoalsDto overfunded = contribute(goal.getId(), alice, 12_000).goal();

    assertAll(
        () -> assertEquals(12_000, overfunded.getCurrentAmount()),
        () -> assertThat(overfunded.getRemainingAmount()).isZero(),
        () -> assertEquals(100.0, overfunded.getPercentComplete()));
  }

  @Test
  void createContribution_aGoalOnHoldStaysOnHoldWhileBelowTheTarget() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    putOnHold(goal.getId());

    ContributionResult result = contribute(goal.getId(), alice, 1_000);

    assertEquals(SavingGoalStatus.ON_HOLD, result.goal().getStatus());
  }

  @Test
  void createContribution_aGoalOnHoldIsCompletedOnceTheTargetIsReached() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    putOnHold(goal.getId());

    ContributionResult result = contribute(goal.getId(), alice, 10_000);

    assertAll(
        () -> assertEquals(SavingGoalStatus.COMPLETED, result.goal().getStatus()),
        () -> assertEquals(SavingGoalStatus.COMPLETED, getGoalStatus(goal.getId())));
  }

  // ───────── updating contributions ─────────

  @Test
  void updateContribution_recalculatesTheGoal() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    ContributionResult first = contribute(goal.getId(), alice, 2_000);

    ContributionResult result =
        editContribution(
            goal.getId(), first.contribution().getId(), alice, 10_000, "it was bigger");

    assertAll(
        () -> assertEquals(10_000L, result.contribution().getAmount()),
        () -> assertEquals("it was bigger", result.contribution().getNote()),
        () -> assertEquals(SavingGoalStatus.COMPLETED, result.goal().getStatus()),
        () -> assertEquals(SavingGoalStatus.COMPLETED, getGoalStatus(goal.getId())));
  }

  @Test
  void updateContribution_cannotBeReachedThroughAnotherGoal() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto laptop = createGoal(alice, "Laptop", 10_000, null);
    SavingsGoalsDto trip = createGoal(alice, "Trip", 10_000, null);
    UUID tripId = trip.getId();
    UUID contributionId = contribute(laptop.getId(), alice, 1_000).contribution().getId();

    assertThatThrownBy(() -> editContribution(tripId, contributionId, alice, 5, "x"))
        .isInstanceOf(NotFoundException.class)
        .hasMessage(CONTRIBUTION_NOT_FOUND);
  }

  @Test
  void updateContribution_anUnknownContributionIsNotFound() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    UUID goalId = createGoal(alice, "Laptop", 10_000, null).getId();
    UUID falseId = UUID.randomUUID();

    assertThatThrownBy(() -> editContribution(goalId, falseId, alice, 5, "x"))
        .isInstanceOf(NotFoundException.class)
        .hasMessage(CONTRIBUTION_NOT_FOUND);
  }

  @Test
  void updateContribution_aUserCannotEditContributionsOnSomeoneElsesGoal() {
    User alice = saveUser(ALICE_USER);
    User bob = saveFundedUser(BOB_USER, 1_000_000);
    UUID bobsGoalId = createGoal(bob, "Not yours", 10_000, null).getId();
    UUID bobsContributionId = contribute(bobsGoalId, bob, 1_000).contribution().getId();

    assertGoalNotFound(() -> editContribution(bobsGoalId, bobsContributionId, alice, 5, "x"));
    assertEquals(
        1_000,
        savingsContributionRepository.findById(bobsContributionId).orElseThrow().getAmount());
  }

  // ───────── deleting contributions ─────────

  @Test
  void deleteContribution_lowersTheProgress() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    contribute(goal.getId(), alice, 4_000);
    ContributionResult second = contribute(goal.getId(), alice, 6_000);
    assertEquals(SavingGoalStatus.COMPLETED, second.goal().getStatus());

    SavingsGoalsDto after = removeContribution(goal.getId(), second.contribution().getId(), alice);

    assertAll(
        () -> assertEquals(4_000, after.getCurrentAmount()),
        () -> assertEquals(SavingGoalStatus.ACTIVE, after.getStatus()),
        () -> assertEquals(1, savingsContributionRepository.count()));
  }

  @Test
  void deleteContribution_cannotBeReachedThroughAnotherGoal() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto laptop = createGoal(alice, "Laptop", 10_000, null);
    SavingsGoalsDto trip = createGoal(alice, "Trip", 10_000, null);
    UUID tripId = trip.getId();
    UUID contributionId = contribute(laptop.getId(), alice, 1_000).contribution().getId();

    assertThatThrownBy(() -> removeContribution(tripId, contributionId, alice))
        .isInstanceOf(NotFoundException.class)
        .hasMessage(CONTRIBUTION_NOT_FOUND);
    assertEquals(1, savingsContributionRepository.count());
  }

  @Test
  void deleteContribution_anUnknownContributionIsNotFound() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    UUID goalId = createGoal(alice, "Laptop", 10_000, null).getId();
    UUID falseId = UUID.randomUUID();

    assertThatThrownBy(() -> removeContribution(goalId, falseId, alice))
        .isInstanceOf(NotFoundException.class)
        .hasMessage(CONTRIBUTION_NOT_FOUND);
  }

  // ───────── listing contributions ─────────

  @Test
  void listContributions_newestDateFirst() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    SavingsGoal stored = savingsGoalRepository.findById(goal.getId()).orElseThrow();
    saveContribution(stored, alice, 1, LocalDate.of(2026, 2, 20));
    saveContribution(stored, alice, 2, LocalDate.of(2026, 4, 1));
    saveContribution(stored, alice, 3, LocalDate.of(2026, 3, 5));

    assertThat(listContributions(goal.getId(), alice))
        .extracting(SavingsContributionDto::getAmount)
        .containsExactly(2L, 3L, 1L);
  }

  // ───────── updating goals ─────────

  @Test
  void updateGoal_changesItsDetails() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    LocalDate deadline = DateUtil.getTodayDate().plusMonths(6);
    SavingsGoalsDto changes = new SavingsGoalsDto();
    changes.setUser(alice);
    changes.setName("Gaming laptop");
    changes.setTargetAmount(20_000);
    changes.setTargetDate(deadline);
    changes.setIcon("laptop");
    changes.setColor("#1A2B3C");

    SavingsGoalsDto updated = savingsService.updateSavingsGoals(goal.getId(), changes);

    assertAll(
        () -> assertEquals("Gaming laptop", updated.getName()),
        () -> assertEquals(20_000, updated.getTargetAmount()),
        () -> assertEquals(deadline, updated.getTargetDate()),
        () -> assertEquals("laptop", updated.getIcon()),
        () -> assertEquals("#1A2B3C", updated.getColor()),
        () -> assertEquals(20_000, updated.getRemainingAmount()));
  }

  @Test
  void updateGoal_theTargetCannotDropBelowWhatIsAlreadySaved() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    UUID userId = alice.getId();
    UUID goalId = createGoal(alice, "Laptop", 10_000, null).getId();
    contribute(goalId, alice, 6_000);
    SavingsGoalsDto changes = new SavingsGoalsDto();
    changes.setUser(alice);
    changes.setName("Laptop");
    changes.setTargetAmount(5_999);

    assertThatThrownBy(() -> savingsService.updateSavingsGoals(goalId, changes))
        .isInstanceOf(UnsupportedActionException.class)
        .hasMessageContaining("lower than the amount already saved");
  }

  @Test
  void updateGoal_loweringTheTargetToTheSavedAmountCompletesTheGoal() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    contribute(goal.getId(), alice, 6_000);
    SavingsGoalsDto changes = new SavingsGoalsDto();
    changes.setUser(alice);
    changes.setName("Laptop");
    changes.setTargetAmount(6_000);

    SavingsGoalsDto updated = savingsService.updateSavingsGoals(goal.getId(), changes);

    assertAll(
        () -> assertEquals(SavingGoalStatus.COMPLETED, updated.getStatus()),
        () -> assertEquals(SavingGoalStatus.COMPLETED, getGoalStatus(goal.getId())));
  }

  @Test
  void updateGoal_raisingTheTargetOfACompletedGoalReopensIt() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    contribute(goal.getId(), alice, 10_000);
    SavingsGoalsDto changes = new SavingsGoalsDto();
    changes.setUser(alice);
    changes.setName("Laptop");
    changes.setTargetAmount(15_000);

    SavingsGoalsDto updated = savingsService.updateSavingsGoals(goal.getId(), changes);

    assertAll(
        () -> assertEquals(SavingGoalStatus.ACTIVE, updated.getStatus()),
        () -> assertEquals(5_000, updated.getRemainingAmount()),
        () -> assertEquals(SavingGoalStatus.ACTIVE, getGoalStatus(goal.getId())));
  }

  @Test
  void updateGoal_savesTheRequestedStatus() {
    User alice = saveUser(ALICE_USER);
    UUID goalId = createGoal(alice, "Laptop", 10_000, null).getId();
    SavingsGoalsDto changes = buildSavingsGoalDto(alice, "Laptop", 10_000, null);
    changes.setStatus(SavingGoalStatus.ON_HOLD);

    savingsService.updateSavingsGoals(goalId, changes);

    assertEquals(SavingGoalStatus.ON_HOLD, getGoalStatus(goalId));
  }

  @Test
  void updateGoal_rejectsANewPastDateButKeepsAnUnchangedOne() {
    User alice = saveUser(ALICE_USER);
    UUID goalId = createGoal(alice, "Laptop", 10_000, null).getId();
    LocalDate past = DateUtil.getTodayDate().minusDays(1);
    SavingsGoalsDto changes = buildSavingsGoalDto(alice, "Laptop", 10_000, past);

    assertThatThrownBy(() -> savingsService.updateSavingsGoals(goalId, changes))
        .isInstanceOf(UnsupportedActionException.class);

    SavingsGoal stored = savingsGoalRepository.findById(goalId).orElseThrow();
    stored.setTargetDate(past);
    savingsGoalRepository.save(stored);

    assertEquals(past, savingsService.updateSavingsGoals(goalId, changes).getTargetDate());
  }

  // ───────── deleting goals ─────────

  @Test
  void deleteGoal_isASoftDelete() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Laptop", 10_000, null);
    contribute(goal.getId(), alice, 1_000);

    savingsService.deleteSavingsGoals(goal.getId(), alice.getId());

    assertGoalNotFound(() -> savingsService.getSavingsGoals(goal.getId(), alice.getId()));
    assertAll(
        () ->
            assertNotNull(
                savingsGoalRepository.findById(goal.getId()).orElseThrow().getDeletedAt()),
        () -> assertThat(savingsService.listSavingsGoals(alice.getId(), MARCH)).isEmpty());
  }

  // ───────── other users' goals ─────────

  @Test
  void accessControl_aUserCannotTouchSomeoneElsesGoal() {
    User alice = saveUser(ALICE_USER);
    SavingsGoalsDto alicesChanges = buildSavingsGoalDto(alice, "Mine", 1, null);
    User bob = saveFundedUser(BOB_USER, 1_000_000);
    UUID bobsGoalId = createGoal(bob, "Not yours", 10_000, null).getId();

    assertGoalNotFound(() -> savingsService.getSavingsGoals(bobsGoalId, alice.getId()));
    assertGoalNotFound(() -> savingsService.updateSavingsGoals(bobsGoalId, alicesChanges));
    assertGoalNotFound(() -> savingsService.deleteSavingsGoals(bobsGoalId, alice.getId()));
    assertGoalNotFound(() -> contribute(bobsGoalId, alice, 100));
    assertGoalNotFound(() -> listContributions(bobsGoalId, alice));
    assertGoalNotFound(() -> removeContribution(bobsGoalId, UUID.randomUUID(), alice));
  }

  // ───────── listing goals ─────────

  @Test
  void listGoals_newestFirstWithTheirTotalsAndWhatWasAddedInTheMonth() {
    User alice = saveUser(ALICE_USER);
    User bob = saveUser(BOB_USER);
    SavingsGoal laptop = saveGoal(alice, "Laptop", 10_000);
    SavingsGoal trip = saveGoal(alice, "Trip", 5_000);
    SavingsGoal deleted = saveGoal(alice, "Deleted", 1_000);
    SavingsGoal othersGoal = saveGoal(bob, "Not mine", 1_000);
    Instant now = Instant.now();
    backdateGoal(laptop.getId(), now.minus(Duration.ofDays(2)));
    backdateGoal(trip.getId(), now.minus(Duration.ofDays(1)));
    saveContribution(laptop, alice, 200, LocalDate.of(2026, 3, 5));
    saveContribution(laptop, alice, 300, LocalDate.of(2026, 2, 20));
    saveContribution(deleted, alice, 999, LocalDate.of(2026, 3, 5));
    saveContribution(othersGoal, bob, 888, LocalDate.of(2026, 3, 5));
    softDelete(deleted);

    List<SavingsGoalsDto> goals = savingsService.listSavingsGoals(alice.getId(), MARCH);

    assertThat(goals).extracting(SavingsGoalsDto::getName).containsExactly("Trip", "Laptop");
    SavingsGoalsDto laptopDto = goals.get(1);
    SavingsGoalsDto tripDto = goals.get(0);
    assertAll(
        () -> assertEquals(500, laptopDto.getCurrentAmount()),
        () -> assertEquals(200, laptopDto.getAddedThisMonth()),
        () -> assertEquals(5.0, laptopDto.getPercentComplete()),
        () -> assertThat(tripDto.getCurrentAmount()).isZero(),
        () -> assertThat(tripDto.getAddedThisMonth()).isZero());
  }

  // ───────── summary ─────────

  @Test
  void getSummary_everythingSavedTheGoalsAndTheMonth() {
    User alice = saveUser(ALICE_USER);
    SavingsGoal laptop = saveGoal(alice, "Laptop", 10_000);
    SavingsGoal trip = saveGoal(alice, "Trip", 5_000);
    SavingsGoal deleted = saveGoal(alice, "Deleted", 99_000);
    saveContribution(laptop, alice, 200, LocalDate.of(2026, 3, 5));
    saveContribution(trip, alice, 300, LocalDate.of(2026, 2, 20));
    saveContribution(deleted, alice, 999, LocalDate.of(2026, 3, 5));
    softDelete(deleted);

    SavingsSummary summary = savingsService.getSummary(alice.getId(), MARCH);

    assertAll(
        () -> assertEquals(500, summary.totalSaved()),
        () -> assertEquals(2, summary.goalCount()),
        () -> assertEquals(15_000, summary.combinedTarget()),
        () -> assertEquals(200, summary.addedThisMonth()),
        () -> assertEquals(200, savingsService.sumContributions(alice.getId(), MARCH)));
  }

  @Test
  void getSummary_aUserWithoutGoalsHasAnEmptySummary() {
    User alice = saveUser(ALICE_USER);

    SavingsSummary summary = savingsService.getSummary(alice.getId(), MARCH);

    assertEquals(new SavingsSummary(0, 0, 0, 0), summary);
  }

  // ───────── pace: monthly amount needed and "on track" ─────────

  @Test
  void pace_spreadsWhatIsLeftOverTheWholeMonthsUntilTheDeadlineRoundingUp() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    // Three whole months and a few days left: 10_000 / 3 = 3_333.33, rounded up.
    LocalDate deadline = DateUtil.getTodayDate().plusMonths(3).plusDays(5);

    SavingsGoalsDto goal = createGoal(alice, "Trip", 10_000, deadline);

    assertEquals(3_334L, goal.getMonthlyNeeded());
  }

  @Test
  void pace_aDeadlineLessThanAMonthAwayNeedsEverythingAtOnce() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);

    SavingsGoalsDto goal = createGoal(alice, "Trip", 10_000, DateUtil.getTodayDate().plusDays(10));

    assertEquals(10_000L, goal.getMonthlyNeeded());
  }

  @Test
  void pace_aGoalThatJustStartedIsOnTrack() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);

    SavingsGoalsDto goal = createGoal(alice, "Trip", 10_000, DateUtil.getTodayDate().plusDays(100));

    assertEquals(Boolean.TRUE, goal.getOnTrack());
  }

  @Test
  void pace_aGoalPastItsDeadlineIsNeverOnTrack() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);

    SavingsGoalsDto goal = createGoal(alice, "Trip", 10_000, DateUtil.getTodayDate().minusDays(1));

    assertAll(
        () -> assertEquals(Boolean.FALSE, goal.getOnTrack()),
        () -> assertEquals(10_000L, goal.getMonthlyNeeded()));
  }

  @Test
  void pace_aDeadlineOfTodayIsAlreadyOverdue() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);

    SavingsGoalsDto goal = createGoal(alice, "Trip", 10_000, DateUtil.getTodayDate());

    assertAll(
        () -> assertEquals(Boolean.FALSE, goal.getOnTrack()),
        () -> assertEquals(10_000L, goal.getMonthlyNeeded()));
  }

  @Test
  void pace_aFinishedGoalNeedsNothingMoreAndIsOnTrack() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoal(alice, "Trip", 10_000, DateUtil.getTodayDate().plusDays(100));

    SavingsGoalsDto finished = contribute(goal.getId(), alice, 10_000).goal();

    assertAll(
        () -> assertEquals(0L, finished.getMonthlyNeeded()),
        () -> assertEquals(Boolean.TRUE, finished.getOnTrack()));
  }

  @Test
  void pace_savingSlowerThanTheClockMeansBehindSchedule() {
    // 60 of 100 days have passed, so 60% of the target should be saved by now.
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoalCreated60DaysAgoWithDeadlineIn40Days(alice);

    contribute(goal.getId(), alice, 3_000); // only 30%

    assertEquals(
        Boolean.FALSE, savingsService.getSavingsGoals(goal.getId(), alice.getId()).getOnTrack());
  }

  @Test
  void pace_savingFasterThanTheClockMeansOnTrack() {
    User alice = saveFundedUser(ALICE_USER, 1_000_000);
    SavingsGoalsDto goal = createGoalCreated60DaysAgoWithDeadlineIn40Days(alice);

    contribute(goal.getId(), alice, 7_000); // 70%

    assertEquals(
        Boolean.TRUE, savingsService.getSavingsGoals(goal.getId(), alice.getId()).getOnTrack());
  }

  // ───────── helpers ─────────

  private User saveFundedUser(String name, long income) {
    User user = saveUser(name);
    saveTransaction(user, INCOME, SALARY, income);
    return user;
  }

  private SavingsGoalsDto buildSavingsGoalDto(
      User owner, String name, long target, LocalDate targetDate) {
    SavingsGoalsDto dto = new SavingsGoalsDto();
    dto.setUser(owner);
    dto.setName(name);
    dto.setTargetAmount(target);
    dto.setTargetDate(targetDate);
    return dto;
  }

  private SavingsContributionDto buildSavingsContributionDto(UUID goalId, User user, long amount) {
    SavingsContributionDto dto = new SavingsContributionDto();
    dto.setGoalId(goalId);
    dto.setUser(user);
    dto.setAmount(amount);
    dto.setContributedBy(user.getEmail());
    return dto;
  }

  private SavingsGoalsDto createGoal(User owner, String name, long target, LocalDate targetDate) {
    return savingsService.createSavingsGoals(buildSavingsGoalDto(owner, name, target, targetDate));
  }

  /** The creation time is stamped by auditing, so it is rewritten in SQL to age the goal. */
  private SavingsGoalsDto createGoalCreated60DaysAgoWithDeadlineIn40Days(User owner) {
    SavingsGoalsDto goal = createGoal(owner, "Trip", 10_000, DateUtil.getTodayDate().plusDays(40));
    backdateGoal(goal.getId(), Instant.now().minus(Duration.ofDays(60)));
    return goal;
  }

  private void putOnHold(UUID goalId) {
    SavingsGoal stored = savingsGoalRepository.findById(goalId).orElseThrow();
    stored.setStatus(SavingGoalStatus.ON_HOLD);
    savingsGoalRepository.save(stored);
  }

  private ContributionResult contribute(UUID goalId, User user, long amount) {
    return savingsService.createContribution(
        goalId, buildSavingsContributionDto(goalId, user, amount));
  }

  private ContributionResult editContribution(
      UUID goalId, UUID contributionId, User user, long amount, String note) {
    SavingsContributionDto changes = new SavingsContributionDto();
    changes.setUser(user);
    changes.setAmount(amount);
    changes.setNote(note);
    return inSession(() -> savingsService.updateContribution(goalId, contributionId, changes));
  }

  private List<SavingsContributionDto> listContributions(UUID goalId, User user) {
    return inSession(() -> savingsService.listContributions(goalId, user.getId()));
  }

  private SavingsGoalsDto removeContribution(UUID goalId, UUID contributionId, User user) {
    return savingsService.deleteContribution(goalId, contributionId, user.getId());
  }

  private SavingGoalStatus getGoalStatus(UUID goalId) {
    return savingsGoalRepository.findById(goalId).orElseThrow().getStatus();
  }

  private static void assertGoalNotFound(ThrowingCallable call) {
    assertThatThrownBy(call).isInstanceOf(NotFoundException.class).hasMessage(GOAL_NOT_FOUND);
  }
}
