package nest.com.budget_app.services;

import static nest.com.budget_app.constants.TestConstants.DUMMY_FIRST_NAME;
import static nest.com.budget_app.constants.TestConstants.DUMMY_HASH_PASSWORD;
import static nest.com.budget_app.constants.TestConstants.DUMMY_LAST_NAME;
import static nest.com.budget_app.constants.TestConstants.DUMMY_USERNAME;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.function.Supplier;
import nest.com.budget_app.configs.BaseTest;
import nest.com.budget_app.entities.Budget;
import nest.com.budget_app.entities.SavingsContribution;
import nest.com.budget_app.entities.SavingsGoal;
import nest.com.budget_app.entities.Transaction;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.enums.TransactionFlow;
import nest.com.budget_app.repositories.BudgetRepository;
import nest.com.budget_app.repositories.SavingsContributionRepository;
import nest.com.budget_app.repositories.SavingsGoalRepository;
import nest.com.budget_app.repositories.TransactionRepository;
import nest.com.budget_app.repositories.UserRepository;
import nest.com.budget_app.utils.MoneyUtil;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

abstract class BaseServiceTest extends BaseTest {

  protected static final String TEST_DESCRIPTION = "test transaction";
  protected static final String ALICE_USER = "alice";
  protected static final String BOB_USER = "bob";

  @Autowired protected UserRepository userRepository;
  @Autowired protected TransactionRepository transactionRepository;
  @Autowired protected BudgetRepository budgetRepository;
  @Autowired protected SavingsGoalRepository savingsGoalRepository;
  @Autowired protected SavingsContributionRepository savingsContributionRepository;
  @Autowired protected JdbcTemplate jdbcTemplate;
  @Autowired protected TransactionTemplate transactionTemplate;

  @BeforeEach
  protected void cleanDatabase() {
    jdbcTemplate.execute("TRUNCATE TABLE users CASCADE");
  }

  protected <T> T inSession(Supplier<T> call) {
    return transactionTemplate.execute(status -> call.get());
  }

  // ───────── users ─────────

  protected User saveUser(String name) {
    return saveUserWithEmail(name + "@example.com");
  }

  protected User saveUser() {
    return saveUserWithEmail(UUID.randomUUID() + "@example.com");
  }

  // ───────── transactions ─────────

  protected Transaction saveTransaction(
      User user, TransactionFlow flow, Category category, long amount) {
    return saveTransaction(user, flow, category, amount, TEST_DESCRIPTION, null);
  }

  protected Transaction saveTransaction(
      User user, TransactionFlow flow, Category category, long amount, Instant createdAt) {
    return saveTransaction(user, flow, category, amount, TEST_DESCRIPTION, createdAt);
  }

  /** A null {@code createdAt} keeps the auditing timestamp (now). */
  protected Transaction saveTransaction(
      User user,
      TransactionFlow flow,
      Category category,
      long amount,
      String description,
      Instant createdAt) {
    Transaction transaction = new Transaction();
    transaction.setUser(user);
    transaction.setTransactionFlow(flow);
    transaction.setCategory(category);
    transaction.setAmount(amount);
    transaction.setDescription(description);
    Transaction saved = transactionRepository.save(transaction);
    if (createdAt != null) {
      setCreatedAt("transactions", saved.getId(), createdAt);
    }
    return saved;
  }

  protected Transaction softDelete(Transaction transaction) {
    transaction.setDeletedAt(Instant.now());
    return transactionRepository.save(transaction);
  }

  // ───────── budgets ─────────

  protected Budget saveBudget(User user, Category category, long amount, YearMonth period) {
    Budget budget = new Budget();
    budget.setUser(user);
    budget.setCategory(category);
    budget.setAmount(amount);
    budget.setBudgetCycle(BudgetCycle.MONTHLY);
    budget.setCreatedMonth(period.getMonth());
    budget.setYearCreated(period.getYear());
    return budgetRepository.save(budget);
  }

  protected Budget softDelete(Budget budget) {
    budget.setDeletedAt(Instant.now());
    return budgetRepository.save(budget);
  }

  // ───────── savings ─────────

  protected SavingsGoal saveGoal(User user, String name, long targetAmount) {
    return saveGoal(user, name, targetAmount, null);
  }

  protected SavingsGoal saveGoal(User user, String name, long targetAmount, LocalDate targetDate) {
    SavingsGoal goal = new SavingsGoal();
    goal.setUser(user);
    goal.setName(name);
    goal.setTargetAmount(targetAmount);
    goal.setTargetDate(targetDate);
    return savingsGoalRepository.save(goal);
  }

  protected SavingsGoal softDelete(SavingsGoal goal) {
    goal.setDeletedAt(Instant.now());
    return savingsGoalRepository.save(goal);
  }

  protected SavingsContribution saveContribution(
      SavingsGoal goal, User user, long amount, LocalDate contributedAt) {
    SavingsContribution contribution = new SavingsContribution();
    contribution.setGoal(goal);
    contribution.setUser(user);
    contribution.setAmount(amount);
    contribution.setContributedAt(contributedAt);
    contribution.setContributedBy(user.getEmail());
    return savingsContributionRepository.save(contribution);
  }

  protected void backdateGoal(UUID goalId, Instant createdAt) {
    setCreatedAt("savings_goals", goalId, createdAt);
  }

  // ───────── private helpers ─────────

  private User saveUserWithEmail(String email) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(DUMMY_HASH_PASSWORD);
    user.setUsername(DUMMY_USERNAME);
    user.setFirstName(DUMMY_FIRST_NAME);
    user.setLastName(DUMMY_LAST_NAME);
    user.setCurrency(MoneyUtil.DEFAULT_CURRENCY);
    return userRepository.save(user);
  }

  private void setCreatedAt(String table, UUID id, Instant createdAt) {
    jdbcTemplate.update(
        "UPDATE " + table + " SET created_at = ? WHERE id = ?",
        OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC),
        id);
  }
}
