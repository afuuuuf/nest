package nest.com.budget_app.controllers.dtos.responses;

import java.time.Month;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.enums.Category;

public record BudgetListItemResponse(
    String id,
    BudgetCycle budgetCycle,
    Category category,
    long amount,
    long spent,
    long remainingBudget,
    Month createdMonth,
    int yearCreated) {}
