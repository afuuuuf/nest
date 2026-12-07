package nest.com.budget_app.services.impl;

import java.time.Month;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nest.com.budget_app.dtos.BudgetDto;
import nest.com.budget_app.entities.Budget;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.exceptions.NotFoundException;
import nest.com.budget_app.exceptions.UnsupportedActionException;
import nest.com.budget_app.mappers.BudgetMapper;
import nest.com.budget_app.repositories.BudgetRepository;
import nest.com.budget_app.services.BudgetService;
import nest.com.budget_app.utils.DateUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class BudgetServiceImpl implements BudgetService {

  private static final String DUPLICATED_BUDGET_ERROR_MSG =
      "Budget for category %s in %s already exists.";
  private static final String BUDGET_NOT_FOUND_MSG = "Budget for category %s in %s not found.";

  private final BudgetRepository budgetRepository;
  private final BudgetMapper budgetMapper;

  @Override
  public BudgetDto createBudget(BudgetDto budgetDto, User user) {
    Month month = DateUtil.getCurrentMonth();
    int year = DateUtil.getCurrentYear();
    log.info(
        "User {} is creating a budget for {} in {} cycle, and for amount of {}, on {} {}",
        user.getEmail(),
        budgetDto.getCategory(),
        budgetDto.getBudgetCycle(),
        budgetDto.getAmount(),
        month,
        year);
    if (budgetDto.getCategory() != null
        && budgetRepository.existsByCategoryAndCreatedMonthAndUser_IdAndDeletedAtIsNull(
            budgetDto.getCategory(), month, user.getId())) {

      throw new UnsupportedActionException(
          DUPLICATED_BUDGET_ERROR_MSG.formatted(budgetDto.getCategory(), month));
    }
    Budget budget = budgetMapper.toEntity(budgetDto, month, year);
    budget.setUser(user);
    Budget savedBudget = budgetRepository.save(budget);
    log.info("Successfully created budget for {}", user.getEmail());
    return budgetMapper.toDto(savedBudget);
  }

  @Override
  public BudgetDto editBudget(BudgetDto budgetDto) {
    log.info(
        "User {} is updating the budget for {} in {} cycle, and for amount of {}",
        budgetDto.getUser().getEmail(),
        budgetDto.getCategory(),
        budgetDto.getBudgetCycle(),
        budgetDto.getAmount(),
        budgetDto.getCreatedMonth(),
        budgetDto.getYearCreated());
    Budget budget =
        getBudgetEntityByCategoryAndMonthAndYearAndUserId(
            budgetDto.getCategory(),
            budgetDto.getCreatedMonth(),
            budgetDto.getYearCreated(),
            budgetDto.getUser().getId());
    budget.setAmount(budgetDto.getAmount());
    Budget savedBudget = budgetRepository.save(budget);
    return budgetMapper.toDto(savedBudget);
  }

  @Override
  public Page<BudgetDto> getBudgets(UUID userId, YearMonth targetedYearMonth, int page, int size) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    return null;
  }

  @Override
  public BudgetDto getBudgetDetails(Category category, YearMonth targetedYearMonth, UUID userId) {
    int year = targetedYearMonth.getYear();
    Month month = targetedYearMonth.getMonth();
    Budget budget =
        getBudgetEntityByCategoryAndMonthAndYearAndUserId(category, month, year, userId);
    return budgetMapper.toDto(budget);
  }

  @Override
  public List<BudgetDto> getBudgetListByYearAndMonth(int year, Month month, UUID userId) {
    return budgetMapper.toDtos(
        budgetRepository.findByYearCreatedAndCreatedMonthAndUser_IdAndDeletedAtIsNull(
            year, month, userId));
  }

  private Budget getBudgetEntityByCategoryAndMonthAndYearAndUserId(
      Category category, Month month, int year, UUID userId) {
    return budgetRepository
        .findByCategoryAndCreatedMonthAndYearCreatedAndUser_Id(category, month, year, userId)
        .orElseThrow(() -> new NotFoundException(BUDGET_NOT_FOUND_MSG.formatted(category, month)));
  }
}
