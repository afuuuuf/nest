package nest.com.budget_app.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Month;
import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import nest.com.budget_app.controllers.dtos.requests.SavingsContributionRequest;
import nest.com.budget_app.controllers.dtos.requests.SavingsGoalEditRequest;
import nest.com.budget_app.controllers.dtos.requests.SavingsGoalUpsertRequest;
import nest.com.budget_app.controllers.dtos.responses.SavingsContributionListResponse;
import nest.com.budget_app.controllers.dtos.responses.SavingsContributionResultResponse;
import nest.com.budget_app.controllers.dtos.responses.SavingsGoalListResponse;
import nest.com.budget_app.controllers.dtos.responses.SavingsGoalResponse;
import nest.com.budget_app.dtos.SavingsSummary;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.mappers.SavingsContributionMapper;
import nest.com.budget_app.mappers.SavingsGoalsMapper;
import nest.com.budget_app.services.SavingsService;
import nest.com.budget_app.utils.DateUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/savings")
@RequiredArgsConstructor
@Validated
public class SavingController {

  private final SavingsService savingsService;
  private final SavingsGoalsMapper savingsGoalsMapper;
  private final SavingsContributionMapper savingsContributionMapper;

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public SavingsGoalResponse createSavingsGoals(
      @AuthenticationPrincipal User user, @Valid @RequestBody SavingsGoalUpsertRequest request) {
    return Optional.of(request)
        .map(r -> savingsGoalsMapper.toDto(r, user))
        .map(savingsService::createSavingsGoals)
        .map(savingsGoalsMapper::toResp)
        .orElseThrow();
  }

  @PutMapping("/{id}")
  public SavingsGoalResponse updateSavingsGoals(
      @AuthenticationPrincipal User user,
      @PathVariable UUID id,
      @Valid @RequestBody SavingsGoalEditRequest request) {
    return Optional.of(request)
        .map(savingsGoalsMapper::toDto)
        .map(changes -> savingsService.updateSavingsGoals(id, user.getId(), changes))
        .map(savingsGoalsMapper::toResp)
        .orElseThrow();
  }

  @GetMapping("/{id}")
  public SavingsGoalResponse getSavingsGoals(
      @AuthenticationPrincipal User user, @PathVariable UUID id) {
    return Optional.of(user)
        .map(User::getId)
        .map(userId -> savingsService.getSavingsGoals(id, userId))
        .map(savingsGoalsMapper::toResp)
        .orElseThrow();
  }

  @GetMapping
  public SavingsGoalListResponse listSavingsGoals(
      @AuthenticationPrincipal User user,
      @RequestParam(required = false) @Min(2000) @Max(2100) Integer year,
      @RequestParam(required = false) Month month) {
    YearMonth target =
        (year != null && month != null)
            ? YearMonth.of(year, month)
            : DateUtil.getCurrentYearMonth();
    return savingsGoalsMapper.toListResp(savingsService.listSavingsGoals(user.getId(), target));
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteSavingsGoals(@AuthenticationPrincipal User user, @PathVariable UUID id) {
    savingsService.deleteSavingsGoals(id, user.getId());
  }

  @PostMapping("/{id}/contributions")
  @ResponseStatus(HttpStatus.CREATED)
  public SavingsContributionResultResponse createContribution(
      @AuthenticationPrincipal User user,
      @PathVariable UUID id,
      @Valid @RequestBody SavingsContributionRequest request) {
    return Optional.of(request)
        .map(r -> savingsContributionMapper.toDto(r, user))
        .map(dto -> savingsService.createContribution(id, dto))
        .map(savingsContributionMapper::toResultResp)
        .orElseThrow();
  }

  @GetMapping("/{id}/contributions")
  public SavingsContributionListResponse listContributions(
      @AuthenticationPrincipal User user, @PathVariable UUID id) {
    return Optional.of(user)
        .map(User::getId)
        .map(userId -> savingsService.listContributions(id, userId))
        .map(savingsContributionMapper::toListResp)
        .orElseThrow();
  }

  @PutMapping("/{id}/contributions/{contributionId}")
  public SavingsContributionResultResponse updateContribution(
      @AuthenticationPrincipal User user,
      @PathVariable UUID id,
      @PathVariable UUID contributionId,
      @Valid @RequestBody SavingsContributionRequest request) {
    return Optional.of(request)
        .map(r -> savingsContributionMapper.toDto(r, user))
        .map(dto -> savingsService.updateContribution(id, contributionId, dto))
        .map(savingsContributionMapper::toResultResp)
        .orElseThrow();
  }

  @DeleteMapping("/{id}/contributions/{contributionId}")
  public SavingsGoalResponse deleteContribution(
      @AuthenticationPrincipal User user,
      @PathVariable UUID id,
      @PathVariable UUID contributionId) {
    return Optional.of(user)
        .map(User::getId)
        .map(userId -> savingsService.deleteContribution(id, contributionId, userId))
        .map(savingsGoalsMapper::toResp)
        .orElseThrow();
  }

  @GetMapping("/summary")
  public SavingsSummary summary(
      @AuthenticationPrincipal User user,
      @RequestParam(required = false) Integer year,
      @RequestParam(required = false) Integer month) {
    YearMonth target =
        (year != null && month != null)
            ? YearMonth.of(year, month)
            : DateUtil.getCurrentYearMonth();
    return savingsService.getSummary(user.getId(), target);
  }
}
