package nest.com.budget_app.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Currency;
import java.util.UUID;
import nest.com.budget_app.config.BaseTest;
import nest.com.budget_app.dtos.TransactionFilter;
import nest.com.budget_app.entities.Transaction;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.enums.TransactionFlow;
import nest.com.budget_app.repositories.specifications.TransactionSpecifications;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

class TransactionRepositoryIntegrationTest extends BaseTest {

  @Autowired private TransactionRepository transactionRepository;
  @Autowired private UserRepository userRepository;

  @Test
  void aggregatesOnlyActiveTransactionsForTheRequestedUserAndFlow() {
    User owner = saveUser("transaction-owner@example.com");
    User other = saveUser("transaction-other@example.com");
    saveTransaction(owner, 10_000L, TransactionFlow.INCOME, Category.SALARY, "Monthly salary");
    saveTransaction(owner, 2_500L, TransactionFlow.EXPENSE, Category.GROCERIES, "Groceries");
    Transaction deleted =
        saveTransaction(owner, 900L, TransactionFlow.EXPENSE, Category.GROCERIES, "Old groceries");
    deleted.setDeletedAt(java.time.Instant.now());
    transactionRepository.saveAndFlush(deleted);
    saveTransaction(other, 50_000L, TransactionFlow.INCOME, Category.SALARY, "Other salary");

    assertThat(transactionRepository.sumAllByFlow(TransactionFlow.INCOME, owner.getId()))
        .isEqualTo(10_000L);
    assertThat(transactionRepository.sumAllByFlow(TransactionFlow.EXPENSE, owner.getId()))
        .isEqualTo(2_500L);
    assertThat(transactionRepository.sumAllByFlow(TransactionFlow.INCOME, UUID.randomUUID()))
        .isZero();
  }

  @Test
  void specificationFiltersByDescriptionCategoryAndSoftDeletion() {
    User owner = saveUser("filter-owner@example.com");
    saveTransaction(owner, 1_000L, TransactionFlow.EXPENSE, Category.DINING, "Lunch at cafe");
    saveTransaction(owner, 2_000L, TransactionFlow.EXPENSE, Category.GROCERIES, "Weekly groceries");
    Transaction deleted =
        saveTransaction(
            owner, 3_000L, TransactionFlow.EXPENSE, Category.DINING, "Deleted cafe visit");
    deleted.setDeletedAt(java.time.Instant.now());
    transactionRepository.saveAndFlush(deleted);

    var results =
        transactionRepository.findAll(
            TransactionSpecifications.from(
                owner.getId(), new TransactionFilter(null, Category.DINING, null, null, "CAFE")),
            PageRequest.of(0, 10));

    assertThat(results.getContent()).hasSize(1);
    assertThat(results.getContent().getFirst().getDescription()).isEqualTo("Lunch at cafe");
  }

  private Transaction saveTransaction(
      User user, long amount, TransactionFlow flow, Category category, String description) {
    Transaction transaction = new Transaction();
    transaction.setUser(user);
    transaction.setAmount(amount);
    transaction.setTransactionFlow(flow);
    transaction.setCategory(category);
    transaction.setDescription(description);
    return transactionRepository.saveAndFlush(transaction);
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
