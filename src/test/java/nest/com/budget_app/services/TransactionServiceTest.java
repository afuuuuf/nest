package nest.com.budget_app.services;

import static nest.com.budget_app.enums.Category.ENTERTAINMENT;
import static nest.com.budget_app.enums.Category.FOOD;
import static nest.com.budget_app.enums.Category.INVESTMENTS;
import static nest.com.budget_app.enums.Category.RENT;
import static nest.com.budget_app.enums.Category.SALARY;
import static nest.com.budget_app.enums.Category.SHOPPING;
import static nest.com.budget_app.enums.Category.TRANSPORT;
import static nest.com.budget_app.enums.Category.TRAVEL;
import static nest.com.budget_app.enums.TransactionFlow.EXPENSE;
import static nest.com.budget_app.enums.TransactionFlow.INCOME;
import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import nest.com.budget_app.dtos.DashboardDto;
import nest.com.budget_app.dtos.TransactionDto;
import nest.com.budget_app.dtos.TransactionFilter;
import nest.com.budget_app.entities.Transaction;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.enums.TransactionFlow;
import nest.com.budget_app.exceptions.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;

class TransactionServiceTest extends BaseServiceTest {

  private static final String DUMMY_DESCRIPTION = "Description";
  private static final String TRANSACTION_NOT_FOUND_MESSAGE = "Transaction %s id for %s not found.";
  private static final Instant WINDOW_START = Instant.parse("2026-03-01T00:00:00Z");
  private static final Instant WINDOW_END = Instant.parse("2026-04-01T00:00:00Z");
  private static final Instant BASE_TIME = Instant.parse("2026-03-10T00:00:00Z");
  private static final TransactionFilter NO_FILTER =
      new TransactionFilter(null, null, null, null, null);

  @Autowired private TransactionService transactionService;

  // ───────── create ─────────

  @Test
  void createTransaction_ShouldCreateTransaction() {
    User user = saveUser();

    TransactionDto createdDto =
        transactionService.createTransaction(buildTransactionDto(user, TRAVEL, EXPENSE, 5_000L));

    Transaction entity = getTransactionEntityByIdAndUserId(createdDto.getId(), user.getId());
    assertAll(
        () -> assertEquals(entity.getId(), createdDto.getId()),
        () -> assertNotNull(entity.getUser()),
        () -> assertEquals(5_000L, entity.getAmount()),
        () -> assertEquals(TRAVEL, entity.getCategory()),
        () -> assertEquals(EXPENSE, entity.getTransactionFlow()),
        () -> assertEquals(DUMMY_DESCRIPTION, entity.getDescription()),
        () -> assertNotNull(entity.getCreatedAt()),
        () -> assertNotNull(entity.getUpdatedAt()),
        () -> assertNull(entity.getDeletedAt()),
        () -> assertEquals(entity.getAmount(), createdDto.getAmount()),
        () -> assertEquals(entity.getCategory(), createdDto.getCategory()),
        () -> assertEquals(entity.getTransactionFlow(), createdDto.getTransactionFlow()));
  }

  // ───────── list ─────────

  @Test
  void getTransactions_ShouldFilterByTransactionFlow() {
    User user = saveUser();
    saveTransaction(user, INCOME, SALARY, 5_000L);
    saveTransaction(user, EXPENSE, FOOD, 1_000L);
    TransactionFilter filter = new TransactionFilter(EXPENSE, null, null, null, null);

    Page<TransactionDto> result = transactionService.getTransactions(user.getId(), filter, 0, 10);

    assertThat(result.getContent())
        .hasSize(1)
        .allSatisfy(transaction -> assertThat(transaction.getTransactionFlow()).isEqualTo(EXPENSE));
  }

  @Test
  void getTransactions_ShouldFilterByCategory() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, FOOD, 1_000L);
    saveTransaction(user, EXPENSE, TRAVEL, 2_000L);
    TransactionFilter filter = new TransactionFilter(null, FOOD, null, null, null);

    Page<TransactionDto> result = transactionService.getTransactions(user.getId(), filter, 0, 10);

    assertThat(result.getContent())
        .hasSize(1)
        .allSatisfy(transaction -> assertThat(transaction.getCategory()).isEqualTo(FOOD));
  }

  @Test
  void getTransactions_ShouldFilterByDescriptionIgnoringCase() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, FOOD, 1_000L, "Lunch at McDonald's", null);
    saveTransaction(user, EXPENSE, TRAVEL, 2_000L, "Grab ride", null);
    TransactionFilter filter = new TransactionFilter(null, null, null, null, "lUnCh");

    Page<TransactionDto> result = transactionService.getTransactions(user.getId(), filter, 0, 10);

    assertThat(result.getContent())
        .extracting(TransactionDto::getDescription)
        .containsExactly("Lunch at McDonald's");
  }

  @Test
  void getTransactions_ShouldIgnoreABlankDescriptionFilter() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, FOOD, 1_000L);
    saveTransaction(user, EXPENSE, TRAVEL, 2_000L);
    TransactionFilter filter = new TransactionFilter(null, null, null, null, "   ");

    Page<TransactionDto> result = transactionService.getTransactions(user.getId(), filter, 0, 10);

    assertThat(result.getContent()).hasSize(2);
  }

  @Test
  void getTransactions_ShouldIncludeTheFromInstantAndExcludeTheToInstant() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, FOOD, 1, "too early", BASE_TIME.minusSeconds(120));
    saveTransaction(user, EXPENSE, FOOD, 1, "at from", BASE_TIME.minusSeconds(60));
    saveTransaction(user, EXPENSE, FOOD, 1, "inside", BASE_TIME);
    saveTransaction(user, EXPENSE, FOOD, 1, "at to", BASE_TIME.plusSeconds(60));
    TransactionFilter filter =
        new TransactionFilter(
            null, null, BASE_TIME.minusSeconds(60), BASE_TIME.plusSeconds(60), null);

    Page<TransactionDto> result = transactionService.getTransactions(user.getId(), filter, 0, 10);

    assertThat(result.getContent())
        .extracting(TransactionDto::getDescription)
        .containsExactly("inside", "at from");
  }

  @Test
  void getTransactions_FromAndToCanBeUsedOnTheirOwn() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, FOOD, 1, "early", BASE_TIME.minusSeconds(60));
    saveTransaction(user, EXPENSE, FOOD, 1, "middle", BASE_TIME);
    saveTransaction(user, EXPENSE, FOOD, 1, "late", BASE_TIME.plusSeconds(60));

    Page<TransactionDto> fromOnly =
        transactionService.getTransactions(
            user.getId(), new TransactionFilter(null, null, BASE_TIME, null, null), 0, 10);
    Page<TransactionDto> toOnly =
        transactionService.getTransactions(
            user.getId(), new TransactionFilter(null, null, null, BASE_TIME, null), 0, 10);

    assertAll(
        () ->
            assertThat(fromOnly.getContent())
                .extracting(TransactionDto::getDescription)
                .containsExactly("late", "middle"),
        () ->
            assertThat(toOnly.getContent())
                .extracting(TransactionDto::getDescription)
                .containsExactly("early"));
  }

  @Test
  void getTransactions_ShouldReturnNewestFirst() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, FOOD, 1, "middle", BASE_TIME);
    saveTransaction(user, EXPENSE, FOOD, 1, "oldest", BASE_TIME.minusSeconds(60));
    saveTransaction(user, EXPENSE, FOOD, 1, "newest", BASE_TIME.plusSeconds(60));

    Page<TransactionDto> result =
        transactionService.getTransactions(user.getId(), NO_FILTER, 0, 10);

    assertThat(result.getContent())
        .extracting(TransactionDto::getDescription)
        .containsExactly("newest", "middle", "oldest");
  }

  @Test
  void getTransactions_ShouldReturnCorrectPageAndSize() {
    User user = saveUser();
    for (int i = 0; i < 5; i++) {
      saveTransaction(user, EXPENSE, FOOD, 1_000L);
    }

    Page<TransactionDto> result = transactionService.getTransactions(user.getId(), NO_FILTER, 0, 2);

    assertAll(
        () -> assertThat(result.getContent()).hasSize(2),
        () -> assertEquals(5, result.getTotalElements()),
        () -> assertEquals(3, result.getTotalPages()),
        () -> assertThat(result.getNumber()).isZero(),
        () -> assertEquals(2, result.getSize()));
  }

  @Test
  void getTransactions_ShouldReturnTheRequestedPage() {
    User user = saveUser();
    for (int i = 1; i <= 5; i++) {
      saveTransaction(user, EXPENSE, FOOD, 1, "t" + i, BASE_TIME.plusSeconds(i));
    }

    Page<TransactionDto> secondPage =
        transactionService.getTransactions(user.getId(), NO_FILTER, 1, 2);
    Page<TransactionDto> lastPage =
        transactionService.getTransactions(user.getId(), NO_FILTER, 2, 2);

    assertAll(
        () ->
            assertThat(secondPage.getContent())
                .extracting(TransactionDto::getDescription)
                .containsExactly("t3", "t2"),
        () ->
            assertThat(lastPage.getContent())
                .extracting(TransactionDto::getDescription)
                .containsExactly("t1"));
  }

  @Test
  void getTransactions_ShouldExcludeDeletedTransactions() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, FOOD, 1_000L);
    TransactionDto deleted =
        transactionService.createTransaction(buildTransactionDto(user, FOOD, EXPENSE, 2_000L));
    transactionService.deleteTransaction(deleted.getId(), user);

    Page<TransactionDto> result =
        transactionService.getTransactions(user.getId(), NO_FILTER, 0, 10);

    assertThat(result.getContent())
        .hasSize(1)
        .extracting(TransactionDto::getId)
        .doesNotContain(deleted.getId());
  }

  @Test
  void getTransactions_ShouldOnlyReturnTheUsersOwnTransactions() {
    User alice = saveUser();
    User bob = saveUser();
    saveTransaction(alice, EXPENSE, FOOD, 1_000L, "alices", null);
    saveTransaction(bob, EXPENSE, FOOD, 2_000L, "bobs", null);

    Page<TransactionDto> result =
        transactionService.getTransactions(alice.getId(), NO_FILTER, 0, 10);

    assertThat(result.getContent())
        .extracting(TransactionDto::getDescription)
        .containsExactly("alices");
  }

  // ───────── recent ─────────

  @Test
  void getRecentTransactions_ShouldReturnTheNewestWithinTheLimit() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, FOOD, 1, "oldest", BASE_TIME.minusSeconds(60));
    saveTransaction(user, EXPENSE, FOOD, 1, "middle", BASE_TIME);
    saveTransaction(user, INCOME, SALARY, 1, "newest", BASE_TIME.plusSeconds(60));

    List<TransactionDto> recentTransactions =
        transactionService.getRecentTransactions(user.getId(), 2);

    assertThat(recentTransactions)
        .extracting(TransactionDto::getDescription)
        .containsExactly("newest", "middle");
  }

  @Test
  void getRecentTransactions_ShouldExcludeDeletedTransactions() {
    User user = saveUser();
    TransactionDto activeTransaction =
        transactionService.createTransaction(buildTransactionDto(user, SHOPPING, INCOME, 1_000L));
    TransactionDto deletedTransaction =
        transactionService.createTransaction(buildTransactionDto(user, RENT, EXPENSE, 2_000L));
    transactionService.deleteTransaction(deletedTransaction.getId(), user);

    List<TransactionDto> recentTransactions =
        transactionService.getRecentTransactions(user.getId(), 10);

    assertThat(recentTransactions)
        .extracting(TransactionDto::getId)
        .containsExactly(activeTransaction.getId());
  }

  @Test
  void getRecentTransactions_ShouldOnlyReturnTheUsersOwnTransactions() {
    User alice = saveUser();
    User bob = saveUser();
    saveTransaction(alice, EXPENSE, FOOD, 1_000L, "alices", null);
    saveTransaction(bob, EXPENSE, FOOD, 2_000L, "bobs", null);

    assertThat(transactionService.getRecentTransactions(alice.getId(), 10))
        .extracting(TransactionDto::getDescription)
        .containsExactly("alices");
  }

  // ───────── details ─────────

  @Test
  void getTransactionDetails_ShouldReturnTransaction() {
    User user = saveUser();
    TransactionDto createdDto =
        transactionService.createTransaction(buildTransactionDto(user, SHOPPING, EXPENSE, 5_000L));

    TransactionDto transactionDto =
        transactionService.getTransactionDetails(createdDto.getId(), user);

    assertAll(
        () -> assertEquals(createdDto.getId(), transactionDto.getId()),
        () -> assertNotNull(transactionDto.getUser()),
        () -> assertEquals(5_000L, transactionDto.getAmount()),
        () -> assertEquals(SHOPPING, transactionDto.getCategory()),
        () -> assertEquals(EXPENSE, transactionDto.getTransactionFlow()),
        () -> assertEquals(DUMMY_DESCRIPTION, transactionDto.getDescription()),
        () -> assertNotNull(transactionDto.getCreatedAt()),
        () -> assertNotNull(transactionDto.getUpdatedAt()),
        () -> assertNull(transactionDto.getDeletedAt()));
  }

  @Test
  void getTransactionDetails_ShouldThrowNotFoundException_WhenTransactionIsDeleted() {
    User user = saveUser();
    Transaction transaction = softDelete(saveTransaction(user, EXPENSE, FOOD, 5_000L));
    UUID transactionId = transaction.getId();

    assertThatThrownBy(() -> transactionService.getTransactionDetails(transactionId, user))
        .isInstanceOf(NotFoundException.class)
        .hasMessage(TRANSACTION_NOT_FOUND_MESSAGE.formatted(transactionId, user.getUsername()));
  }

  @Test
  void getTransactionDetails_ShouldThrowNotFoundException_WhenTransactionDoesNotExist() {
    User user = saveUser();
    UUID transactionId = UUID.randomUUID();

    assertThatThrownBy(() -> transactionService.getTransactionDetails(transactionId, user))
        .isInstanceOf(NotFoundException.class)
        .hasMessage(TRANSACTION_NOT_FOUND_MESSAGE.formatted(transactionId, user.getUsername()));
  }

  @Test
  void getTransactionDetails_ShouldThrowNotFoundException_WhenTransactionBelongsToAnotherUser() {
    User alice = saveUser();
    User bob = saveUser();
    UUID alicesTransactionId = saveTransaction(alice, EXPENSE, FOOD, 5_000L).getId();

    assertThatThrownBy(() -> transactionService.getTransactionDetails(alicesTransactionId, bob))
        .isInstanceOf(NotFoundException.class)
        .hasMessage(
            TRANSACTION_NOT_FOUND_MESSAGE.formatted(alicesTransactionId, bob.getUsername()));
  }

  // ───────── delete ─────────

  @Test
  void deleteTransaction_ShouldSoftDeleteTransaction() {
    User user = saveUser();
    Transaction transaction = saveTransaction(user, EXPENSE, ENTERTAINMENT, 5_000L);

    transactionService.deleteTransaction(transaction.getId(), user);

    Transaction deletedTransaction = getTransactionEntityById(transaction.getId());
    assertAll(
        () -> assertNotNull(deletedTransaction.getDeletedAt()),
        () ->
            assertThat(
                    transactionRepository.findByIdAndUser_IdAndDeletedAtIsNull(
                        transaction.getId(), user.getId()))
                .isEmpty());
  }

  @Test
  void deleteTransaction_ShouldThrowNotFoundException_WhenTransactionDoesNotExist() {
    User user = saveUser();
    UUID transactionId = UUID.randomUUID();

    assertThatThrownBy(() -> transactionService.deleteTransaction(transactionId, user))
        .isInstanceOf(NotFoundException.class)
        .hasMessage(TRANSACTION_NOT_FOUND_MESSAGE.formatted(transactionId, user.getUsername()));
  }

  @Test
  void deleteTransaction_ShouldThrowNotFoundException_WhenTransactionBelongsToAnotherUser() {
    User alice = saveUser();
    User bob = saveUser();
    UUID alicesTransactionId = saveTransaction(alice, EXPENSE, FOOD, 5_000L).getId();

    assertThatThrownBy(() -> transactionService.deleteTransaction(alicesTransactionId, bob))
        .isInstanceOf(NotFoundException.class)
        .hasMessage(
            TRANSACTION_NOT_FOUND_MESSAGE.formatted(alicesTransactionId, bob.getUsername()));
    assertNull(getTransactionEntityById(alicesTransactionId).getDeletedAt());
  }

  // ───────── sums ─────────

  @Test
  void getTransactionSumByTransactionFlowType_ShouldReturnTotalIncome() {
    User user = saveUser();
    saveTransaction(user, INCOME, SALARY, 10_000L);
    saveTransaction(user, INCOME, INVESTMENTS, 5_000L);
    saveTransaction(user, EXPENSE, TRANSPORT, 2_000L);

    assertEquals(
        15_000L, transactionService.getTransactionSumByTransactionFlowType(INCOME, user.getId()));
  }

  @Test
  void getTransactionSumByTransactionFlowType_ShouldReturnTotalExpenses() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, TRAVEL, 2_000L);
    saveTransaction(user, EXPENSE, SHOPPING, 3_000L);
    saveTransaction(user, INCOME, SALARY, 10_000L);

    assertEquals(
        5_000L, transactionService.getTransactionSumByTransactionFlowType(EXPENSE, user.getId()));
  }

  @Test
  void getTransactionSumByTransactionFlowType_ShouldIgnoreDeletedAndOtherUsersTransactions() {
    User alice = saveUser();
    User bob = saveUser();
    saveTransaction(alice, EXPENSE, FOOD, 1_000L);
    softDelete(saveTransaction(alice, EXPENSE, FOOD, 2_000L));
    saveTransaction(bob, EXPENSE, FOOD, 4_000L);

    assertEquals(
        1_000L, transactionService.getTransactionSumByTransactionFlowType(EXPENSE, alice.getId()));
  }

  @Test
  void getTransactionSumByTransactionFlowType_ShouldBeZeroWithoutTransactions() {
    User user = saveUser();

    assertThat(transactionService.getTransactionSumByTransactionFlowType(INCOME, user.getId()))
        .isZero();
  }

  @Test
  void getTransactionSumByTransactionFlowTypeInPeriodTime_ShouldOnlyCountTheWindow() {
    User user = saveUser();
    User other = saveUser();
    saveTransaction(user, INCOME, SALARY, 1_000L, WINDOW_START);
    saveTransaction(user, INCOME, SALARY, 2_000L, BASE_TIME);
    saveTransaction(user, INCOME, SALARY, 4_000L, WINDOW_END.minusSeconds(1));
    saveTransaction(user, INCOME, SALARY, 8_000L, WINDOW_END);
    saveTransaction(user, INCOME, SALARY, 16_000L, WINDOW_START.minusSeconds(1));
    saveTransaction(user, EXPENSE, FOOD, 32_000L, BASE_TIME);
    saveTransaction(other, INCOME, SALARY, 64_000L, BASE_TIME);
    softDelete(saveTransaction(user, INCOME, SALARY, 128_000L, BASE_TIME));

    long totalIncome =
        transactionService.getTransactionSumByTransactionFlowTypeInPeriodTime(
            INCOME, user.getId(), WINDOW_START, WINDOW_END);

    assertEquals(7_000L, totalIncome);
  }

  @Test
  void getTransactionSumByCategory_ShouldGroupExpensesByCategory() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, FOOD, 1_000L, BASE_TIME);
    saveTransaction(user, EXPENSE, FOOD, 2_000L, BASE_TIME);
    saveTransaction(user, EXPENSE, TRAVEL, 3_000L, BASE_TIME);
    saveTransaction(user, INCOME, SALARY, 10_000L, BASE_TIME);

    List<DashboardDto.CategorySpending> result =
        transactionService.getTransactionSumByCategory(user.getId(), WINDOW_START, WINDOW_END);

    assertThat(result)
        .extracting(
            DashboardDto.CategorySpending::getCategory, DashboardDto.CategorySpending::getTotal)
        .containsExactlyInAnyOrder(tuple(FOOD, 3_000L), tuple(TRAVEL, 3_000L));
  }

  @Test
  void getTransactionSumByCategory_ShouldExcludeDeletedTransactions() {
    User user = saveUser();
    saveTransaction(user, EXPENSE, FOOD, 1_000L, BASE_TIME);
    softDelete(saveTransaction(user, EXPENSE, FOOD, 2_000L, BASE_TIME));

    List<DashboardDto.CategorySpending> result =
        transactionService.getTransactionSumByCategory(user.getId(), WINDOW_START, WINDOW_END);

    assertThat(result)
        .singleElement()
        .satisfies(spending -> {
          assertThat(spending.getCategory()).isEqualTo(FOOD);
          assertThat(spending.getTotal()).isEqualTo(1_000L);
        });
  }

  @Test
  void getTransactionSumByCategory_ShouldOnlyCountTheWindowAndTheUsersOwnTransactions() {
    User alice = saveUser();
    User bob = saveUser();
    saveTransaction(alice, EXPENSE, FOOD, 1_000L, WINDOW_START);
    saveTransaction(alice, EXPENSE, FOOD, 2_000L, WINDOW_END);
    saveTransaction(alice, EXPENSE, FOOD, 4_000L, WINDOW_START.minusSeconds(1));
    saveTransaction(bob, EXPENSE, FOOD, 8_000L, BASE_TIME);

    List<DashboardDto.CategorySpending> result =
        transactionService.getTransactionSumByCategory(alice.getId(), WINDOW_START, WINDOW_END);

    assertThat(result)
        .singleElement()
        .satisfies(spending -> assertThat(spending.getTotal()).isEqualTo(1_000L));
  }

  // ───────── calculations ─────────

  @Test
  void calculatesNetCashFlow() {
    assertAll(
        () -> assertEquals(6_500L, transactionService.getNetCashFlow(10_000L, 3_500L)),
        () -> assertEquals(1_000, transactionService.getNetCashFlow(1_500, 500)),
        () -> assertThat(transactionService.getNetCashFlow(0, 0)).isZero());
  }

  @Test
  void calculatesNetSavingsRateAsPercentageOfIncome() {
    assertAll(
        () -> assertEquals(75.0, transactionService.getNetSavingsRate(1_000, 250)),
        () -> assertEquals(65.0, transactionService.getNetSavingsRate(10_000L, 3_500L)),
        () -> assertThat(transactionService.getNetSavingsRate(1_000, 1_000)).isZero());
  }

  @Test
  void calculatesNegativeSavingsRateWhenExpensesExceedIncome() {
    assertEquals(-50.0, transactionService.getNetSavingsRate(1_000, 1_500));
  }

  @Test
  void returnsZeroSavingsRateWhenThereIsNoIncome() {
    assertThat(transactionService.getNetSavingsRate(0L, 3_500L)).isZero();
  }

  @Test
  void calculatesSavingsRateWithDecimalPrecision() {
    assertThat(transactionService.getNetSavingsRate(3, 1)).isCloseTo(66.67, within(0.01));
  }

  // ───────── helpers ─────────

  private TransactionDto buildTransactionDto(
      User user, Category category, TransactionFlow transactionFlow, long amount) {
    TransactionDto transactionDto = new TransactionDto();
    transactionDto.setUser(user);
    transactionDto.setDescription(DUMMY_DESCRIPTION);
    transactionDto.setAmount(amount);
    transactionDto.setCategory(category);
    transactionDto.setTransactionFlow(transactionFlow);
    return transactionDto;
  }

  private Transaction getTransactionEntityById(UUID id) {
    return transactionRepository.findById(id).orElseThrow();
  }

  private Transaction getTransactionEntityByIdAndUserId(UUID id, UUID userId) {
    return transactionRepository.findByIdAndUser_IdAndDeletedAtIsNull(id, userId).orElseThrow();
  }
}
