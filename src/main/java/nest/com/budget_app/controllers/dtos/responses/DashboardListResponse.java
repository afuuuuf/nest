package nest.com.budget_app.controllers.dtos.responses;

import java.util.List;
import nest.com.budget_app.dtos.DashboardDto.BudgetOverview;
import nest.com.budget_app.dtos.DashboardDto.CategorySpending;
import nest.com.budget_app.dtos.SavingsSummary;
import nest.com.budget_app.dtos.TransactionDto;

public record DashboardListResponse(
    long totalIncome,
    long totalExpenses,
    long currentBalance,
    double netSavingsRate,
    long savingsTransfers,
    List<BudgetOverview> budgetOverview,
    List<CategorySpending> categorySpending,
    SavingsSummary savings,
    List<TransactionDto> recentTransaction) {}
