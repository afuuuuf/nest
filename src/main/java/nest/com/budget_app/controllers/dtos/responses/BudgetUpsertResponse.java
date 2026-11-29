package nest.com.budget_app.controllers.dtos.responses;

import java.time.Month;
import nest.com.budget_app.enums.Category;

public record BudgetUpsertResponse(
    String id, Category category, Long amount, Month createdMonth, int yearCreated) {}
