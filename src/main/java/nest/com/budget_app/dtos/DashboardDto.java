package nest.com.budget_app.dtos;

import java.util.List;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import nest.com.budget_app.enums.Category;

@Getter
@Setter
@Builder
public class DashboardDto {
  private long totalIncome;
  private long totalExpenses;
  private long currentBalance;
  private double netSavingsRate;
  private long savingsTransfers;
  private List<BudgetOverview> budgetOverview;
  private List<CategorySpending> categorySpending;
  private SavingsSummary savings;
  private List<TransactionDto> recentTransactions;

  @Getter
  @Setter
  @Builder
  public static class BudgetOverview {
    private Category category;
    private long amount;
    private long spent;
    private long remainingBudget;
  }

  @Getter
  @Setter
  @Builder
  public static class CategorySpending {
    Category category;
    long total;
  }
}
