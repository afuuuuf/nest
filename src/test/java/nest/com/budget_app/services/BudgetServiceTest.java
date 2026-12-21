package nest.com.budget_app.services;

import static nest.com.budget_app.constants.DateConstants.ADD_ONE_MONTH_FROM_CURRENT_MONTH;
import static nest.com.budget_app.enums.Category.*;
import static nest.com.budget_app.enums.TransactionFlow.EXPENSE;
import static nest.com.budget_app.enums.TransactionFlow.INCOME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.time.Month;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import nest.com.budget_app.dtos.BudgetDto;
import nest.com.budget_app.dtos.BudgetSummaryDto;
import nest.com.budget_app.entities.Budget;
import nest.com.budget_app.entities.Transaction;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.exceptions.NotFoundException;
import nest.com.budget_app.exceptions.UnsupportedActionException;
import nest.com.budget_app.utils.DateUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BudgetServiceTest extends BaseServiceTest {

  private static final YearMonth MARCH = YearMonth.of(2026, 3);
  private static final YearMonth LONG_AGO = YearMonth.of(2020, 1);
  private static final Instant MARCH_START = DateUtil.startOfMonth(MARCH);

  @Autowired private BudgetService budgetService;

  // ───────── create ─────────

  @Test
  void createBudget_createsABudgetForTheCurrentMonth() {
    User alice = saveUser(ALICE_USER);

    BudgetDto created = budgetService.createBudget(buildBudgetDto(DINING, 50_000, alice));

    assertAll(
        () -> assertNotNull(created.getId()),
        () -> assertEquals(DINING, created.getCategory()),
        () -> assertEquals(50_000L, created.getAmount()),
        () -> assertEquals(BudgetCycle.MONTHLY, created.getBudgetCycle()),
        () -> assertEquals(DateUtil.getCurrentMonth(), created.getCreatedMonth()),
        () -> assertEquals(DateUtil.getCurrentYear(), created.getYearCreated()),
        () -> assertEquals(1, budgetRepository.count()));
  }

  @Test
  void createBudget_rejectsASecondBudgetForTheSameCategoryAndMonth() {
    User alice = saveUser(ALICE_USER);
    budgetService.createBudget(buildBudgetDto(DINING, 50_000, alice));
    BudgetDto duplicate = buildBudgetDto(DINING, 60_000, alice);

    assertThatThrownBy(() -> budgetService.createBudget(duplicate))
        .isInstanceOf(UnsupportedActionException.class)
        .hasMessageContaining("already exists");
    assertEquals(1, budgetRepository.count());
  }

  @Test
  void createBudget_twoUsersCanBothBudgetTheSameCategory() {
    User alice = saveUser(ALICE_USER);
    User bob = saveUser(BOB_USER);

    budgetService.createBudget(buildBudgetDto(DINING, 50_000, alice));
    BudgetDto bobs = budgetService.createBudget(buildBudgetDto(DINING, 70_000, bob));

    assertAll(
        () -> assertEquals(70_000L, bobs.getAmount()),
        () -> assertEquals(2, budgetRepository.count()));
  }

  @Test
  void createBudget_aDeletedBudgetNoLongerBlocksANewOne() {
    User alice = saveUser(ALICE_USER);
    BudgetDto first = budgetService.createBudget(buildBudgetDto(DINING, 50_000, alice));
    softDelete(budgetRepository.findById(first.getId()).orElseThrow());

    BudgetDto second = budgetService.createBudget(buildBudgetDto(DINING, 60_000, alice));

    assertAll(
        () -> assertNotEquals(first.getId(), second.getId()),
        () -> assertEquals(60_000L, second.getAmount()));
  }

  // ───────── edit ─────────

  @Test
  void editBudget_editingChangesTheAmountAndCycleButKeepsThePeriod() {
    User alice = saveUser(ALICE_USER);
    BudgetDto created = budgetService.createBudget(buildBudgetDto(DINING, 50_000, alice));
    BudgetDto edit = buildBudgetDto(DINING, 70_000, alice);
    edit.setId(created.getId());
    edit.setBudgetCycle(BudgetCycle.YEARLY);

    BudgetDto updated = budgetService.editBudget(edit);

    assertAll(
        () -> assertEquals(created.getId(), updated.getId()),
        () -> assertEquals(70_000L, updated.getAmount()),
        () -> assertEquals(BudgetCycle.YEARLY, updated.getBudgetCycle()),
        () -> assertEquals(created.getCreatedMonth(), updated.getCreatedMonth()),
        () -> assertEquals(created.getYearCreated(), updated.getYearCreated()),
        () -> assertEquals(1, budgetRepository.count()));
  }

  @Test
  void editBudget_theCategoryOfAnExistingBudgetCannotBeChanged() {
    User alice = saveUser(ALICE_USER);
    BudgetDto created = budgetService.createBudget(buildBudgetDto(FREELANCE, 50_000, alice));
    BudgetDto edit = buildBudgetDto(RENT, 50_000, alice);
    edit.setId(created.getId());

    assertThatThrownBy(() -> budgetService.editBudget(edit))
        .isInstanceOf(UnsupportedActionException.class)
        .hasMessageContaining("can't be changed");
  }

  @Test
  void editBudget_aBudgetCanBeMovedToAFreePeriod() {
    User alice = saveUser(ALICE_USER);
    BudgetDto created = budgetService.createBudget(buildBudgetDto(UTILITIES, 50_000, alice));
    BudgetDto edit = buildBudgetDto(UTILITIES, 50_000, alice);
    edit.setId(created.getId());
    edit.setCreatedMonth(Month.JANUARY);
    edit.setYearCreated(2020);

    BudgetDto moved = budgetService.editBudget(edit);

    assertAll(
        () -> assertEquals(Month.JANUARY, moved.getCreatedMonth()),
        () -> assertEquals(2020, moved.getYearCreated()));
  }

  @Test
  void editBudget_movingOnlyTheMonthKeepsTheYear() {
    User alice = saveUser(ALICE_USER);
    BudgetDto created = budgetService.createBudget(buildBudgetDto(UTILITIES, 50_000, alice));
    Month nextMonth = created.getCreatedMonth().plus(1);
    BudgetDto edit = buildBudgetDto(UTILITIES, 50_000, alice);
    edit.setId(created.getId());
    edit.setCreatedMonth(nextMonth);

    BudgetDto moved = budgetService.editBudget(edit);

    assertAll(
        () -> assertEquals(nextMonth, moved.getCreatedMonth()),
        () -> assertEquals(created.getYearCreated(), moved.getYearCreated()));
  }

  @Test
  void editBudget_aBudgetCannotBeMovedOntoAnExistingOneForTheSameCategory() {
    User alice = saveUser(ALICE_USER);
    BudgetDto created = budgetService.createBudget(buildBudgetDto(HEALTH, 50_000, alice));
    saveBudget(alice, HEALTH, 1, LONG_AGO);
    BudgetDto edit = buildBudgetDto(HEALTH, 50_000, alice);
    edit.setId(created.getId());
    edit.setCreatedMonth(LONG_AGO.getMonth());
    edit.setYearCreated(LONG_AGO.getYear());

    assertThatThrownBy(() -> budgetService.editBudget(edit))
        .isInstanceOf(UnsupportedActionException.class)
        .hasMessageContaining("already exists");
  }

  @Test
  void editBudget_editingAnUnknownBudgetFails() {
    BudgetDto edit = buildBudgetDto(FOOD, 1, saveUser(BOB_USER));
    edit.setId(UUID.randomUUID());

    assertThatThrownBy(() -> budgetService.editBudget(edit))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining("not found");
  }

  @Test
  void editBudget_aUserCannotEditSomeoneElsesBudget() {
    User alice = saveUser(ALICE_USER);
    User bob = saveUser(BOB_USER);
    BudgetDto bobsBudget = budgetService.createBudget(buildBudgetDto(FOOD, 1_000, bob));
    BudgetDto edit = buildBudgetDto(FOOD, 50_000, alice);
    edit.setId(bobsBudget.getId());

    assertThatThrownBy(() -> budgetService.editBudget(edit))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining(bobsBudget.getId().toString());
    assertEquals(
        1_000L, budgetService.getBudgetDetails(bobsBudget.getId(), bob.getId()).getAmount());
  }

  @Test
  void editBudget_aDeletedBudgetCannotBeEdited() {
    User alice = saveUser(ALICE_USER);
    BudgetDto created = budgetService.createBudget(buildBudgetDto(FOOD, 1_000, alice));
    softDelete(budgetRepository.findById(created.getId()).orElseThrow());
    BudgetDto edit = buildBudgetDto(FOOD, 50_000, alice);
    edit.setId(created.getId());

    assertThatThrownBy(() -> budgetService.editBudget(edit))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining("not found");
  }

  // ───────── get details ─────────

  @Test
  void getDetails_returnsABudgetOnlyToItsOwner() {
    User alice = saveUser(ALICE_USER);
    UUID otherUserId = saveUser(BOB_USER).getId();
    UUID createdBudgetId = budgetService.createBudget(buildBudgetDto(FOOD, 50_000, alice)).getId();

    assertAll(
        () ->
            assertEquals(
                50_000L,
                budgetService.getBudgetDetails(createdBudgetId, alice.getId()).getAmount()),
        () ->
            assertThatThrownBy(() -> budgetService.getBudgetDetails(createdBudgetId, otherUserId))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(createdBudgetId.toString()));
  }

  @Test
  void getDetails_aDeletedBudgetIsNotFound() {
    User alice = saveUser(ALICE_USER);
    UUID userId = alice.getId();
    Budget budget = saveBudget(alice, FOOD, 50_000, MARCH);
    UUID budgetId = budget.getId();
    softDelete(budget);

    assertThatThrownBy(() -> budgetService.getBudgetDetails(budgetId, userId))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining(budget.getId().toString());
  }

  // ───────── get list ─────────

  @Test
  void getList_listsTheBudgetsOfAPeriodWithWhatWasSpentAndWhatIsLeft() {
    User alice = saveUser(ALICE_USER);
    saveBudget(alice, FOOD, 50_000, MARCH);
    saveBudget(alice, TRAVEL, 1_000, MARCH);
    spend(alice, FOOD, 12_000, 2);
    spend(alice, FOOD, 3_000, 3);
    spend(alice, TRAVEL, 4_000, 4);
    spend(alice, RENT, 90_000, 5);
    saveTransaction(alice, INCOME, FOOD, 777, MARCH_START.plus(Duration.ofDays(6)));
    spend(alice, FOOD, 999, -3);
    softDelete(spend(alice, FOOD, 5_555, 7));

    List<BudgetSummaryDto> summaries = budgetService.getBudgetsList(alice.getId(), MARCH);

    assertThat(summaries).hasSize(2);
    BudgetSummaryDto food = byCategory(summaries, FOOD);
    BudgetSummaryDto travel = byCategory(summaries, TRAVEL);
    assertAll(
        () -> assertEquals(50_000, food.amount()),
        () -> assertEquals(15_000, food.spent()),
        () -> assertEquals(35_000, food.remainingBudget()),
        () -> assertEquals(Month.MARCH, food.createdMonth()),
        () -> assertEquals(2026, food.yearCreated()),
        () -> assertEquals(BudgetCycle.MONTHLY, food.budgetCycle()),
        () -> assertEquals(4_000, travel.spent()),
        () -> assertEquals(-3_000, travel.remainingBudget()));
  }

  @Test
  void getList_aBudgetWithoutSpendingHasItsFullAmountLeft() {
    User alice = saveUser(ALICE_USER);
    saveBudget(alice, FOOD, 50_000, MARCH);

    BudgetSummaryDto food = byCategory(budgetService.getBudgetsList(alice.getId(), MARCH), FOOD);

    assertAll(
        () -> assertThat(food.spent()).isZero(),
        () -> assertEquals(50_000, food.remainingBudget()));
  }

  @Test
  void getList_spendingCountsFromTheFirstInstantOfTheMonthUntilTheNextMonthStarts() {
    User alice = saveUser(ALICE_USER);
    saveBudget(alice, FOOD, 50_000, MARCH);
    Instant aprilStart = DateUtil.startOfMonth(MARCH.plusMonths(ADD_ONE_MONTH_FROM_CURRENT_MONTH));
    saveTransaction(alice, EXPENSE, FOOD, 1_000, MARCH_START);
    saveTransaction(alice, EXPENSE, FOOD, 2_000, aprilStart.minusSeconds(1));
    saveTransaction(alice, EXPENSE, FOOD, 4_000, aprilStart);
    saveTransaction(alice, EXPENSE, FOOD, 8_000, MARCH_START.minusSeconds(1));

    BudgetSummaryDto food = byCategory(budgetService.getBudgetsList(alice.getId(), MARCH), FOOD);

    assertEquals(3_000, food.spent());
  }

  @Test
  void getList_budgetsComeBackInTheOrderTheyWereCreated() {
    User alice = saveUser(ALICE_USER);
    saveBudget(alice, TRAVEL, 1, MARCH);
    saveBudget(alice, FOOD, 2, MARCH);
    saveBudget(alice, RENT, 3, MARCH);

    assertThat(budgetService.getBudgetsList(alice.getId(), MARCH))
        .extracting(BudgetSummaryDto::category)
        .containsExactly(TRAVEL, FOOD, RENT);
  }

  @Test
  void getList_theListIgnoresOtherUsersOtherPeriodsAndDeletedBudgets() {
    User alice = saveUser(ALICE_USER);
    User bob = saveUser(BOB_USER);
    saveBudget(alice, FOOD, 1, MARCH);
    saveBudget(alice, RENT, 2, MARCH.plusMonths(ADD_ONE_MONTH_FROM_CURRENT_MONTH));
    saveBudget(bob, TRAVEL, 3, MARCH);
    softDelete(saveBudget(alice, TRAVEL, 4, MARCH));

    assertThat(budgetService.getBudgetsList(alice.getId(), MARCH))
        .extracting(BudgetSummaryDto::category)
        .containsExactly(FOOD);
  }

  // ───────── get list by year and month ─────────

  @Test
  void getListByYearAndMonth_listsTheBudgetsOfAYearAndMonth() {
    User alice = saveUser(ALICE_USER);
    saveBudget(alice, FOOD, 1, MARCH);
    saveBudget(alice, RENT, 2, MARCH);
    saveBudget(alice, TRAVEL, 3, MARCH.plusMonths(ADD_ONE_MONTH_FROM_CURRENT_MONTH));

    assertThat(budgetService.getBudgetListByYearAndMonth(2026, Month.MARCH, alice.getId()))
        .extracting(BudgetDto::getCategory)
        .containsExactlyInAnyOrder(FOOD, RENT);
  }

  @Test
  void getListByYearAndMonth_ignoresOtherUsersAndDeletedBudgets() {
    User alice = saveUser(ALICE_USER);
    User bob = saveUser(BOB_USER);
    saveBudget(alice, FOOD, 1, MARCH);
    saveBudget(bob, RENT, 2, MARCH);
    softDelete(saveBudget(alice, TRAVEL, 3, MARCH));

    assertThat(budgetService.getBudgetListByYearAndMonth(2026, Month.MARCH, alice.getId()))
        .extracting(BudgetDto::getCategory)
        .containsExactly(FOOD);
  }

  // ───────── helpers ─────────

  private BudgetDto buildBudgetDto(Category category, long amount, User user) {
    BudgetDto dto = new BudgetDto();
    dto.setUser(user);
    dto.setCategory(category);
    dto.setAmount(amount);
    dto.setBudgetCycle(BudgetCycle.MONTHLY);
    return dto;
  }

  private Transaction spend(User user, Category category, long amount, int dayOfMarch) {
    return saveTransaction(
        user, EXPENSE, category, amount, MARCH_START.plus(Duration.ofDays(dayOfMarch)));
  }

  private BudgetSummaryDto byCategory(List<BudgetSummaryDto> list, Category category) {
    return list.stream().filter(s -> s.category() == category).findFirst().orElseThrow();
  }
}
