package nest.com.budget_app.dtos;

import java.time.Month;
import java.util.UUID;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.enums.Category;

public record BudgetSummaryDto(
    UUID id,
    BudgetCycle budgetCycle,
    Category category,
    long amount,
    long spent,
    long remainingBudget,
    Month createdMonth,
    int yearCreated) {}
