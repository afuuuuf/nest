package nest.com.budget_app.services.impl;

import java.time.Instant;
import java.time.Month;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nest.com.budget_app.dtos.BudgetDto;
import nest.com.budget_app.dtos.BudgetSummaryDto;
import nest.com.budget_app.dtos.DashboardDto.CategorySpending;
import nest.com.budget_app.entities.Budget;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.exceptions.NotFoundException;
import nest.com.budget_app.exceptions.UnprocessableException;
import nest.com.budget_app.exceptions.UnsupportedActionException;
import nest.com.budget_app.mappers.BudgetMapper;
import nest.com.budget_app.repositories.BudgetRepository;
import nest.com.budget_app.services.BudgetService;
import nest.com.budget_app.services.TransactionService;
import nest.com.budget_app.utils.DateUtil;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class BudgetServiceImpl implements BudgetService {

  private static final String DUPLICATED_BUDGET_ERROR_MSG =
      "Budget for category %s in %s %d already exists.";
  private static final String BUDGET_NOT_FOUND_MSG = "Budget %s not found.";
  private static final String CATEGORY_LOCKED_MSG =
      "The category of an existing budget can't be changed.";

  private final BudgetRepository budgetRepository;
  private final BudgetMapper budgetMapper;
  private final TransactionService transactionService;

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
    assertNoDuplicate(budgetDto.getCategory(), month, year, user.getId());
    Budget budget = budgetMapper.toEntity(budgetDto, month, year);
    budget.setUser(user);
    Budget savedBudget = budgetRepository.save(budget);
    log.info("Successfully created budget for {}", user.getEmail());
    return budgetMapper.toDto(savedBudget);
  }

  @Override
  public BudgetDto editBudget(BudgetDto budgetDto) {
    UUID userId = budgetDto.getUser().getId();
    log.info(
        "User {} is updating budget {} to cycle {} and amount {}",
        budgetDto.getUser().getEmail(),
        budgetDto.getId(),
        budgetDto.getBudgetCycle(),
        budgetDto.getAmount());
    Budget budget = getBudgetEntityByIdAndUserId(budgetDto.getId(), userId);

    if (budget.getCategory() != budgetDto.getCategory()) {
      throw new UnprocessableException(CATEGORY_LOCKED_MSG);
    }

    Month month = Optional.ofNullable(budgetDto.getCreatedMonth()).orElse(budget.getCreatedMonth());
    int year = Optional.ofNullable(budgetDto.getYearCreated()).orElse(budget.getYearCreated());
    boolean periodChanged = month != budget.getCreatedMonth() || year != budget.getYearCreated();
    if (periodChanged) {
      assertNoDuplicate(budget.getCategory(), month, year, userId);
    }

    budget.setAmount(budgetDto.getAmount());
    budget.setBudgetCycle(budgetDto.getBudgetCycle());
    budget.setCreatedMonth(month);
    budget.setYearCreated(year);
    return budgetMapper.toDto(budgetRepository.save(budget));
  }

  @Override
  public List<BudgetSummaryDto> getBudgetsList(UUID userId, YearMonth targetedYearMonth) {
    Instant start = DateUtil.startOfMonth(targetedYearMonth);
    Instant end = DateUtil.endOfMonth(targetedYearMonth);
    Map<Category, Long> spentByCategory =
        transactionService.getTransactionSumByCategory(userId, start, end).stream()
            .collect(
                Collectors.toMap(
                    CategorySpending::getCategory, CategorySpending::getTotal, Long::sum));

    return budgetRepository
        .findByYearCreatedAndCreatedMonthAndUser_IdAndDeletedAtIsNullOrderByCreatedAtAsc(
            targetedYearMonth.getYear(), targetedYearMonth.getMonth(), userId)
        .stream()
        .map(budget -> {
          long spent = spentByCategory.getOrDefault(budget.getCategory(), 0L);
          return new BudgetSummaryDto(
              budget.getId(),
              budget.getBudgetCycle(),
              budget.getCategory(),
              budget.getAmount(),
              spent,
              budget.getAmount() - spent,
              budget.getCreatedMonth(),
              budget.getYearCreated());
        })
        .toList();
  }

  @Override
  public BudgetDto getBudgetDetails(UUID id, UUID userId) {
    return budgetMapper.toDto(getBudgetEntityByIdAndUserId(id, userId));
  }

  @Override
  public List<BudgetDto> getBudgetListByYearAndMonth(int year, Month month, UUID userId) {
    return budgetMapper.toDtos(
        budgetRepository
            .findByYearCreatedAndCreatedMonthAndUser_IdAndDeletedAtIsNullOrderByCreatedAtAsc(
                year, month, userId));
  }

  private Budget getBudgetEntityByIdAndUserId(UUID id, UUID userId) {
    return budgetRepository
        .findByIdAndUser_IdAndDeletedAtIsNull(id, userId)
        .orElseThrow(() -> new NotFoundException(BUDGET_NOT_FOUND_MSG.formatted(id)));
  }

  private void assertNoDuplicate(Category category, Month month, int year, UUID userId) {
    if (category != null
        && budgetRepository
            .existsByCategoryAndCreatedMonthAndYearCreatedAndUser_IdAndDeletedAtIsNull(
                category, month, year, userId)) {
      throw new UnsupportedActionException(
          DUPLICATED_BUDGET_ERROR_MSG.formatted(category, month, year));
    }
  }
}
