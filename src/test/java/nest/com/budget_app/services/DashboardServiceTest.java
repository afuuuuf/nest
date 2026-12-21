package nest.com.budget_app.services;

import static nest.com.budget_app.enums.Category.FOOD;
import static nest.com.budget_app.enums.Category.RENT;
import static nest.com.budget_app.enums.Category.SALARY;
import static nest.com.budget_app.enums.Category.TRAVEL;
import static nest.com.budget_app.enums.TransactionFlow.EXPENSE;
import static nest.com.budget_app.enums.TransactionFlow.INCOME;
import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import nest.com.budget_app.dtos.DashboardDto;
import nest.com.budget_app.dtos.SavingsSummary;
import nest.com.budget_app.dtos.TransactionDto;
import nest.com.budget_app.entities.SavingsGoal;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.utils.DateUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DashboardServiceTest extends BaseServiceTest {

  private static final YearMonth MARCH_2026 = YearMonth.of(2026, 3);
  private static final Instant MARCH_START = DateUtil.startOfMonth(MARCH_2026);
  private static final Instant APRIL_START = DateUtil.startOfMonth(MARCH_2026.plusMonths(1));

  @Autowired private DashboardService dashboardService;

  @Test
  void aUserWithNoActivityGetsAnAllZeroDashboard() {
    User user = saveUser(ALICE_USER);

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertAll(
        () -> assertThat(dashboard.getTotalIncome()).isZero(),
        () -> assertThat(dashboard.getTotalExpenses()).isZero(),
        () -> assertThat(dashboard.getSavingsTransfers()).isZero(),
        () -> assertThat(dashboard.getCurrentBalance()).isZero(),
        () -> assertThat(dashboard.getNetSavingsRate()).isZero(),
        () -> assertThat(dashboard.getBudgetOverview()).isEmpty(),
        () -> assertThat(dashboard.getCategorySpending()).isEmpty(),
        () -> assertThat(dashboard.getRecentTransactions()).isEmpty(),
        () -> assertEquals(new SavingsSummary(0, 0, 0, 0), dashboard.getSavings()));
  }

  @Test
  void totalsOnlyCountTheRequestedMonth() {
    User user = saveUser(ALICE_USER);
    seedMarch(user);

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertAll(
        () -> assertEquals(300_000, dashboard.getTotalIncome()),
        () -> assertEquals(130_000, dashboard.getTotalExpenses()),
        () -> assertEquals(40_000, dashboard.getSavingsTransfers()));
  }

  @Test
  void theBalanceIsIncomeMinusExpensesMinusWhatWasMovedToSavings() {
    User user = saveUser(ALICE_USER);
    seedMarch(user);

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertEquals(300_000 - 130_000 - 40_000, dashboard.getCurrentBalance());
  }

  @Test
  void theSavingsRateIsTheShareOfIncomeNotSpent() {
    User user = saveUser(ALICE_USER);
    seedMarch(user);

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    // (300_000 - 130_000) / 300_000 = 56.67%; money moved to savings still counts as kept.
    assertThat(dashboard.getNetSavingsRate()).isCloseTo(56.67, within(0.01));
  }

  @Test
  void spendingIsGroupedByCategory() {
    User user = saveUser(ALICE_USER);
    seedMarch(user);

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertThat(dashboard.getCategorySpending())
        .extracting(
            DashboardDto.CategorySpending::getCategory, DashboardDto.CategorySpending::getTotal)
        .containsExactlyInAnyOrder(tuple(FOOD, 30_000L), tuple(RENT, 100_000L));
  }

  @Test
  void budgetsShowWhatIsSpentAndWhatIsLeft() {
    User user = saveUser(ALICE_USER);
    seedMarch(user);

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertThat(dashboard.getBudgetOverview())
        .extracting(
            DashboardDto.BudgetOverview::getCategory,
            DashboardDto.BudgetOverview::getAmount,
            DashboardDto.BudgetOverview::getSpent,
            DashboardDto.BudgetOverview::getRemainingBudget)
        .containsExactlyInAnyOrder(
            tuple(FOOD, 50_000L, 30_000L, 20_000L), tuple(TRAVEL, 80_000L, 0L, 80_000L));
  }

  @Test
  void anOverspentBudgetShowsANegativeRemainder() {
    User user = saveUser(ALICE_USER);
    saveBudget(user, FOOD, 10_000, MARCH_2026);
    saveTransaction(user, EXPENSE, FOOD, 25_000, day(3));

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertThat(dashboard.getBudgetOverview())
        .extracting(
            DashboardDto.BudgetOverview::getCategory,
            DashboardDto.BudgetOverview::getAmount,
            DashboardDto.BudgetOverview::getSpent,
            DashboardDto.BudgetOverview::getRemainingBudget)
        .containsExactly(tuple(FOOD, 10_000L, 25_000L, -15_000L));
  }

  @Test
  void theSavingsSummaryCoversEverythingSavedAndThisMonthsAdditions() {
    User user = saveUser(ALICE_USER);
    seedMarch(user);

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertEquals(new SavingsSummary(45_000, 1, 200_000, 40_000), dashboard.getSavings());
  }

  @Test
  void recentTransactionsAreTheFiveNewestWhateverTheMonth() {
    User user = saveUser(ALICE_USER);
    seedMarch(user);

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertThat(dashboard.getRecentTransactions())
        .extracting(TransactionDto::getDescription)
        .containsExactly("rent", "dinner", "groceries", "salary", "february food");
  }

  @Test
  void spendingMoreThanIsEarnedGivesANegativeBalanceAndSavingsRate() {
    User user = saveUser(ALICE_USER);
    saveTransaction(user, INCOME, SALARY, 100_000, day(5));
    saveTransaction(user, EXPENSE, FOOD, 150_000, day(6));
    SavingsGoal goal = saveGoal(user, "Trip", 50_000);
    saveContribution(goal, user, 10_000, LocalDate.of(2026, 3, 15));

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertAll(
        () -> assertEquals(-60_000, dashboard.getCurrentBalance()),
        () -> assertThat(dashboard.getNetSavingsRate()).isCloseTo(-50.0, within(0.01)));
  }

  @Test
  void expensesWithoutAnyIncomeGiveANegativeBalanceButAZeroSavingsRate() {
    User user = saveUser(ALICE_USER);
    saveTransaction(user, EXPENSE, FOOD, 20_000, day(6));

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertAll(
        () -> assertEquals(-20_000, dashboard.getCurrentBalance()),
        () -> assertThat(dashboard.getNetSavingsRate()).isZero());
  }

  @Test
  void aMonthRunsFromItsFirstInstantUntilTheNextMonthStarts() {
    User user = saveUser(ALICE_USER);
    saveTransaction(user, INCOME, SALARY, 1_000, MARCH_START);
    saveTransaction(user, INCOME, SALARY, 2_000, APRIL_START.minusSeconds(1));
    saveTransaction(user, INCOME, SALARY, 4_000, APRIL_START);
    saveTransaction(user, INCOME, SALARY, 8_000, MARCH_START.minusSeconds(1));

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertEquals(3_000, dashboard.getTotalIncome());
  }

  @Test
  void deletedTransactionsAndBudgetsAreIgnored() {
    User user = saveUser(ALICE_USER);
    saveTransaction(user, INCOME, SALARY, 10_000, "pay", day(1));
    saveTransaction(user, EXPENSE, FOOD, 3_000, "lunch", day(2));
    softDelete(saveTransaction(user, EXPENSE, RENT, 99_000, "deleted rent", day(3)));
    softDelete(saveTransaction(user, INCOME, SALARY, 777, "deleted pay", day(4)));
    softDelete(saveBudget(user, TRAVEL, 80_000, MARCH_2026));

    DashboardDto dashboard = dashboardService.getDashboardDetails(user.getId(), MARCH_2026);

    assertAll(
        () -> assertEquals(10_000, dashboard.getTotalIncome()),
        () -> assertEquals(3_000, dashboard.getTotalExpenses()),
        () ->
            assertThat(dashboard.getCategorySpending())
                .extracting(DashboardDto.CategorySpending::getCategory)
                .containsExactly(FOOD),
        () -> assertThat(dashboard.getBudgetOverview()).isEmpty(),
        () ->
            assertThat(dashboard.getRecentTransactions())
                .extracting(TransactionDto::getDescription)
                .containsExactly("lunch", "pay"));
  }

  @Test
  void anotherUsersDataNeverLeaksIn() {
    User alice = saveUser(ALICE_USER);
    seedMarch(alice);
    User bob = saveUser(BOB_USER);
    saveTransaction(bob, INCOME, SALARY, 999_999, "bobs pay", day(10));
    saveBudget(bob, RENT, 5, MARCH_2026);

    DashboardDto dashboard = dashboardService.getDashboardDetails(bob.getId(), MARCH_2026);

    assertAll(
        () -> assertEquals(999_999, dashboard.getTotalIncome()),
        () -> assertThat(dashboard.getTotalExpenses()).isZero(),
        () -> assertThat(dashboard.getSavingsTransfers()).isZero(),
        () -> assertThat(dashboard.getCategorySpending()).isEmpty(),
        () ->
            assertThat(dashboard.getBudgetOverview())
                .extracting(
                    DashboardDto.BudgetOverview::getCategory, DashboardDto.BudgetOverview::getSpent)
                .containsExactly(tuple(RENT, 0L)),
        () ->
            assertThat(dashboard.getRecentTransactions())
                .extracting(TransactionDto::getDescription)
                .containsExactly("bobs pay"),
        () -> assertEquals(new SavingsSummary(0, 0, 0, 0), dashboard.getSavings()));
  }

  // ───────── helpers ─────────

  /**
   * Income 300k -> Expenses 130k (food 30k, rent 100k) -> 40k saved in March -> plus February
   * noise.
   */
  private void seedMarch(User user) {
    saveTransaction(user, INCOME, SALARY, 300_000, "salary", day(5));
    saveTransaction(user, EXPENSE, FOOD, 20_000, "groceries", day(6));
    saveTransaction(user, EXPENSE, FOOD, 10_000, "dinner", day(7));
    saveTransaction(user, EXPENSE, RENT, 100_000, "rent", day(8));
    saveTransaction(user, EXPENSE, FOOD, 999, "february food", MARCH_START.minusSeconds(60));
    saveTransaction(user, INCOME, SALARY, 111, "february pay", MARCH_START.minusSeconds(120));
    saveBudget(user, FOOD, 50_000, MARCH_2026);
    saveBudget(user, TRAVEL, 80_000, MARCH_2026);
    SavingsGoal goal = saveGoal(user, "Emergency fund", 200_000);
    saveContribution(goal, user, 40_000, LocalDate.of(2026, 3, 12));
    saveContribution(goal, user, 5_000, LocalDate.of(2026, 2, 10));
  }

  private static Instant day(int dayOfMarch) {
    return MARCH_START.plus(Duration.ofDays(dayOfMarch));
  }
}
