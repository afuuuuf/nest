package nest.com.budget_app.repositories;

import static nest.com.budget_app.constants.TestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import nest.com.budget_app.configs.BaseTest;
import nest.com.budget_app.dtos.TransactionFilter;
import nest.com.budget_app.entities.Transaction;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.enums.TransactionFlow;
import nest.com.budget_app.repositories.specifications.TransactionSpecifications;
import nest.com.budget_app.utils.MoneyUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class TransactionRepositoryTest extends BaseTest {

  @Autowired private TransactionRepository transactionRepository;
  @Autowired private UserRepository userRepository;

  @BeforeEach
  void setup() {
    transactionRepository.deleteAll();
    userRepository.deleteAll();
  }

  @Test
  void findTransactionEntityByUserIdAndDeletedAtIsNull() {
    User owner = createUserEntity(DUMMY_EMAIL);
    Transaction created =
        createTransactionEntity(
            owner, 10_000L, TransactionFlow.INCOME, Category.FREELANCE, "Freelance");
    assertThat(
            transactionRepository.findByIdAndUser_IdAndDeletedAtIsNull(
                created.getId(), owner.getId()))
        .isNotEmpty();
    Pageable p = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));
    assertThat(transactionRepository.findByUser_IdAndDeletedAtIsNull(owner.getId(), p))
        .isNotEmpty();
  }

  @Test
  void aggregatesOnlyActiveTransactionsForTheRequestedUserAndFlow() {
    User owner = createUserEntity("transaction-owner@example.com");
    User other = createUserEntity("transaction-other@example.com");
    createTransactionEntity(
        owner, 10_000L, TransactionFlow.INCOME, Category.SALARY, "Monthly salary");
    createTransactionEntity(
        owner, 2_500L, TransactionFlow.EXPENSE, Category.GROCERIES, "Groceries");
    Transaction deleted =
        createTransactionEntity(
            owner, 900L, TransactionFlow.EXPENSE, Category.GROCERIES, "Old groceries");
    deleted.setDeletedAt(java.time.Instant.now());
    transactionRepository.saveAndFlush(deleted);
    createTransactionEntity(
        other, 50_000L, TransactionFlow.INCOME, Category.SALARY, "Other salary");

    assertEquals(
        10_000L, transactionRepository.sumAllByFlow(TransactionFlow.INCOME, owner.getId()));
    assertEquals(
        2_500L, transactionRepository.sumAllByFlow(TransactionFlow.EXPENSE, owner.getId()));
    assertThat(transactionRepository.sumAllByFlow(TransactionFlow.INCOME, UUID.randomUUID()))
        .isZero();
  }

  @Test
  void specificationFiltersByDescriptionCategoryAndSoftDeletion() {
    User owner = createUserEntity(DUMMY_EMAIL);
    createTransactionEntity(
        owner, 1_000L, TransactionFlow.EXPENSE, Category.DINING, "Lunch at cafe");
    createTransactionEntity(
        owner, 2_000L, TransactionFlow.EXPENSE, Category.GROCERIES, "Weekly groceries");
    Transaction deleted =
        createTransactionEntity(
            owner, 3_000L, TransactionFlow.EXPENSE, Category.DINING, "Deleted cafe visit");
    deleted.setDeletedAt(java.time.Instant.now());
    transactionRepository.saveAndFlush(deleted);

    var results =
        transactionRepository.findAll(
            TransactionSpecifications.from(
                owner.getId(), new TransactionFilter(null, Category.DINING, null, null, "CAFE")),
            PageRequest.of(0, 10));

    assertAll(() -> {
      assertThat(results.getContent()).hasSize(1);
      assertEquals("Lunch at cafe", results.getContent().getFirst().getDescription());
    });
  }

  private Transaction createTransactionEntity(
      User user, long amount, TransactionFlow flow, Category category, String description) {
    Transaction transaction = new Transaction();
    transaction.setUser(user);
    transaction.setAmount(amount);
    transaction.setTransactionFlow(flow);
    transaction.setCategory(category);
    transaction.setDescription(description);
    return transactionRepository.saveAndFlush(transaction);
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
