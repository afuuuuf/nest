package nest.com.budget_app.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Month;
import java.time.YearMonth;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import nest.com.budget_app.controllers.dtos.requests.BudgetCreateRequest;
import nest.com.budget_app.controllers.dtos.requests.BudgetUpsertRequest;
import nest.com.budget_app.controllers.dtos.responses.BudgetUpsertResponse;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.mappers.BudgetMapper;
import nest.com.budget_app.services.BudgetService;
import nest.com.budget_app.utils.DateUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/budgets")
@RequiredArgsConstructor
@Validated
public class BudgetController {

  private final BudgetService budgetService;
  private final BudgetMapper budgetMapper;

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public BudgetUpsertResponse createBudget(
      @AuthenticationPrincipal User user, @Valid @RequestBody BudgetCreateRequest request) {
    return Optional.of(request)
        .map(budgetMapper::toDto)
        .map(dto -> budgetService.createBudget(dto, user))
        .map(budgetMapper::toResp)
        .orElseThrow();
  }

  @PutMapping
  public BudgetUpsertResponse editBudget(
      @AuthenticationPrincipal User user,
      @RequestParam Category category,
      @RequestParam Month month,
      @Valid @RequestBody BudgetUpsertRequest request) {
    return Optional.of(request)
        .map(r -> budgetMapper.toDto(r, user, category, month))
        .map(budgetService::editBudget)
        .map(budgetMapper::toResp)
        .orElseThrow();
  }

  @GetMapping
  public BudgetUpsertResponse getBudgetDetails(
      @AuthenticationPrincipal User user,
      @RequestParam Category category,
      @RequestParam(required = false) @Min(2000) @Max(2100) Integer year,
      @RequestParam Month month) {
    YearMonth targetedYearMonth =
        (year != null && month != null)
            ? YearMonth.of(year, month)
            : DateUtil.getCurrentYearMonth();
    return Optional.of(budgetService.getBudgetDetails(category, targetedYearMonth, user.getId()))
        .map(budgetMapper::toResp)
        .orElseThrow();
  }
}
