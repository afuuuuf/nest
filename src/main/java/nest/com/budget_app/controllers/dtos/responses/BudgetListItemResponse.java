package nest.com.budget_app.controllers.dtos.responses;

import java.time.Month;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.enums.Category;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

public record BudgetListItemResponse(
    String id,
    BudgetCycle budgetCycle,
    Category category,
    long amount,
    long spent,
    long remainingBudget,
    @JsonSerialize(using = ToStringSerializer.class) Month createdMonth,
    int yearCreated) {}
