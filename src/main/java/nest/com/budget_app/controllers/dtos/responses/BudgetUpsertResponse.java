package nest.com.budget_app.controllers.dtos.responses;

import java.time.Month;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.enums.Category;

public record BudgetUpsertResponse(
    String id,
    BudgetCycle budgetCycle,
    Category category,
    Long amount,
    Month createdMonth,
    int yearCreated) {}
