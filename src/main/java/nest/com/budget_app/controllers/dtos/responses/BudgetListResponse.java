package nest.com.budget_app.controllers.dtos.responses;

import java.util.List;

public record BudgetListResponse(List<BudgetListItemResponse> items) {}
