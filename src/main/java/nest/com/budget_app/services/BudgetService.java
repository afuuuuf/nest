package nest.com.budget_app.services;

import java.time.Month;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import nest.com.budget_app.dtos.BudgetDto;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.Category;
import org.springframework.data.domain.Page;

public interface BudgetService {
  BudgetDto createBudget(BudgetDto budgetDto, User user);

  BudgetDto editBudget(BudgetDto budgetDto);

  Page<BudgetDto> getBudgets(UUID userId, YearMonth targetedYearMonth, int page, int size);

  BudgetDto getBudgetDetails(Category category, YearMonth targetedYearMonth, UUID userId);

  List<BudgetDto> getBudgetListByYearAndMonth(int year, Month month, UUID userId);
}
