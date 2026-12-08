package nest.com.budget_app.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Month;
import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import nest.com.budget_app.controllers.dtos.requests.BudgetEditRequest;
import nest.com.budget_app.controllers.dtos.requests.BudgetUpsertRequest;
import nest.com.budget_app.controllers.dtos.responses.BudgetListResponse;
import nest.com.budget_app.controllers.dtos.responses.BudgetUpsertResponse;
import nest.com.budget_app.entities.User;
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
      @AuthenticationPrincipal User user, @Valid @RequestBody BudgetUpsertRequest request) {
    return Optional.of(request)
        .map(r -> budgetMapper.toDto(r, user))
        .map(dto -> budgetService.createBudget(dto, user))
        .map(budgetMapper::toResp)
        .orElseThrow();
  }

  @PutMapping("/{id}")
  public BudgetUpsertResponse editBudget(
      @AuthenticationPrincipal User user,
      @PathVariable @NotNull UUID id,
      @Valid @RequestBody BudgetEditRequest request) {
    return Optional.of(request)
        .map(r -> budgetMapper.toDto(r, user, id))
        .map(budgetService::editBudget)
        .map(budgetMapper::toResp)
        .orElseThrow();
  }

  @GetMapping
  public BudgetListResponse getBudgets(
      @AuthenticationPrincipal User user,
      @RequestParam(required = false) @Min(2000) @Max(2100) Integer year,
      @RequestParam(required = false) Month month) {
    YearMonth targetedYearMonth =
        (year != null && month != null)
            ? YearMonth.of(year, month)
            : DateUtil.getCurrentYearMonth();
    return Optional.of(targetedYearMonth)
        .map(yearMonth -> budgetService.getBudgetsList(user.getId(), yearMonth))
        .map(budgetMapper::toListItemResps)
        .map(BudgetListResponse::new)
        .orElseThrow();
  }

  @GetMapping("/{id}")
  public BudgetUpsertResponse getBudgetDetails(
      @AuthenticationPrincipal User user, @PathVariable @NotNull UUID id) {
    return Optional.of(id)
        .map(budgetId -> budgetService.getBudgetDetails(budgetId, user.getId()))
        .map(budgetMapper::toResp)
        .orElseThrow();
  }
}
