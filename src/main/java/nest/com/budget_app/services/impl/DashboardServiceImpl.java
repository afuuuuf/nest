package nest.com.budget_app.services.impl;

import java.time.Instant;
import java.time.Month;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import nest.com.budget_app.dtos.DashboardDto;
import nest.com.budget_app.dtos.DashboardDto.BudgetOverview;
import nest.com.budget_app.dtos.DashboardDto.CategorySpending;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.enums.TransactionFlow;
import nest.com.budget_app.services.BudgetService;
import nest.com.budget_app.services.DashboardService;
import nest.com.budget_app.services.SavingsService;
import nest.com.budget_app.services.TransactionService;
import nest.com.budget_app.utils.DateUtil;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

  private final TransactionService transactionService;
  private final BudgetService budgetService;
  private final SavingsService savingsService;

  @Override
  public DashboardDto getDashboardDetails(UUID userId, YearMonth targetedYearMonth) {
    Instant start = DateUtil.startOfMonth(targetedYearMonth);
    Instant end = DateUtil.endOfMonth(targetedYearMonth);
    int year = targetedYearMonth.getYear();
    Month month = targetedYearMonth.getMonth();

    long totalIncome =
        transactionService.getTransactionSumByTransactionFlowTypeInPeriodTime(
            TransactionFlow.INCOME, userId, start, end);
    long totalExpenses =
        transactionService.getTransactionSumByTransactionFlowTypeInPeriodTime(
            TransactionFlow.EXPENSE, userId, start, end);
    long savingsTransfers = savingsService.sumContributions(userId, targetedYearMonth);
    long currentBalance =
        transactionService.getNetCashFlow(totalIncome, totalExpenses) - savingsTransfers;
    double netSavingsRate = transactionService.getNetSavingsRate(totalIncome, totalExpenses);

    List<CategorySpending> categorySpending =
        transactionService.getTransactionSumByCategory(userId, start, end);
    Map<Category, Long> spentByCategory =
        categorySpending.stream()
            .collect(
                Collectors.toMap(
                    CategorySpending::getCategory, CategorySpending::getTotal, Long::sum));

    List<BudgetOverview> budgetOverviewList =
        budgetService.getBudgetListByYearAndMonth(year, month, userId).stream()
            .map(budget -> {
              long spent = spentByCategory.getOrDefault(budget.getCategory(), 0L);
              return BudgetOverview.builder()
                  .category(budget.getCategory())
                  .amount(budget.getAmount())
                  .spent(spent)
                  .remainingBudget(budget.getAmount() - spent)
                  .build();
            })
            .toList();

    return DashboardDto.builder()
        .totalIncome(totalIncome)
        .totalExpenses(totalExpenses)
        .savingsTransfers(savingsTransfers)
        .currentBalance(currentBalance)
        .netSavingsRate(netSavingsRate)
        .budgetOverview(budgetOverviewList)
        .categorySpending(categorySpending)
        .savings(savingsService.getSummary(userId, targetedYearMonth))
        .recentTransactions(transactionService.getRecentTransactions(userId, 5))
        .build();
  }
}
