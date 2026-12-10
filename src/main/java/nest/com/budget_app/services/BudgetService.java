package nest.com.budget_app.services;

import java.time.Month;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import nest.com.budget_app.dtos.BudgetDto;
import nest.com.budget_app.dtos.BudgetSummaryDto;
import nest.com.budget_app.entities.User;

public interface BudgetService {
  BudgetDto createBudget(BudgetDto budgetDto, User user);

  BudgetDto editBudget(BudgetDto budgetDto);

  List<BudgetSummaryDto> getBudgetsList(UUID userId, YearMonth targetedYearMonth);

  BudgetDto getBudgetDetails(UUID id, UUID userId);

  List<BudgetDto> getBudgetListByYearAndMonth(int year, Month month, UUID userId);
}
