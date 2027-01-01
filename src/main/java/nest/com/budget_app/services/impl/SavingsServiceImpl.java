package nest.com.budget_app.services.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nest.com.budget_app.constants.DateConstants;
import nest.com.budget_app.dtos.*;
import nest.com.budget_app.entities.SavingsContribution;
import nest.com.budget_app.entities.SavingsGoal;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.SavingGoalStatus;
import nest.com.budget_app.enums.TransactionFlow;
import nest.com.budget_app.exceptions.NotFoundException;
import nest.com.budget_app.exceptions.UnsupportedActionException;
import nest.com.budget_app.mappers.SavingsContributionMapper;
import nest.com.budget_app.mappers.SavingsGoalsMapper;
import nest.com.budget_app.repositories.SavingsContributionRepository;
import nest.com.budget_app.repositories.SavingsGoalRepository;
import nest.com.budget_app.services.SavingsService;
import nest.com.budget_app.services.TransactionService;
import nest.com.budget_app.utils.DateUtil;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class SavingsServiceImpl implements SavingsService {

  private static final String GOAL_NOT_FOUND = "Saving Goals Not Found";
  private static final String CONTRIBUTION_NOT_FOUND = "Saving Contribution Not Found";

  private final SavingsGoalsMapper savingsGoalsMapper;
  private final SavingsContributionMapper savingsContributionMapper;
  private final SavingsGoalRepository savingsGoalRepository;
  private final SavingsContributionRepository savingsContributionRepository;
  private final TransactionService transactionService;

  @Override
  public SavingsGoalsDto createSavingsGoals(SavingsGoalsDto dto) {
    SavingsGoal goal = savingsGoalsMapper.toEntity(dto);
    goal.setStatus(SavingGoalStatus.ACTIVE);
    SavingsGoal saved = savingsGoalRepository.save(goal);
    log.info("Created savings goal. goalId={}, userId={}", saved.getId(), dto.getUser().getId());
    return withProgress(savingsGoalsMapper.toDto(saved), 0L);
  }

  @Override
  public SavingsGoalsDto updateSavingsGoals(UUID goalId, SavingsGoalsDto changes) {
    UUID userId = changes.getUser().getId();
    SavingsGoal goal = getSavingsGoalByIdAndUserId(goalId, userId);
    long savedAmount = savingsContributionRepository.sumAmountByGoalId(goalId);
    if (changes.getTargetAmount() < savedAmount) {
      throw new UnsupportedActionException("Target cannot be lower than the amount already saved");
    }
    LocalDate newDate = changes.getTargetDate();
    if (newDate != null
        && !newDate.equals(goal.getTargetDate())
        && !DateUtil.isAfterDate(newDate, DateUtil.getTodayDate())) {
      throw new UnsupportedActionException("Target date must be in the future");
    }
    savingsGoalsMapper.updateEntity(changes, goal);
    if (changes.getStatus() != null) {
      goal.setStatus(changes.getStatus());
    }
    SavingsGoal saved = savingsGoalRepository.save(goal);
    SavingsGoalsDto result = refreshGoalProgress(saved);
    log.info(
        "Updated savings goal. goalId={}, userId={}, status={}",
        goalId,
        userId,
        result.getStatus());
    return result;
  }

  @Override
  public SavingsGoalsDto getSavingsGoals(UUID goalId, UUID userId) {
    SavingsGoal goal = getSavingsGoalByIdAndUserId(goalId, userId);
    long current = savingsContributionRepository.sumAmountByGoalId(goal.getId());
    return withProgress(savingsGoalsMapper.toDto(goal), current);
  }

  @Override
  public List<SavingsGoalsDto> listSavingsGoals(UUID userId, YearMonth targetedYearMonth) {
    List<SavingsGoal> goals =
        savingsGoalRepository.findByUser_IdAndDeletedAtIsNullOrderByCreatedAtDesc(userId);

    Map<UUID, Long> totals =
        savingsContributionRepository.sumByGoalForUser(userId).stream()
            .collect(Collectors.toMap(GoalTotal::goalId, GoalTotal::total));

    Map<UUID, Long> added =
        savingsContributionRepository
            .sumByGoalForUserBetween(
                userId,
                targetedYearMonth.atDay(DateConstants.FIRST_DAY_OF_THE_MONTH),
                targetedYearMonth
                    .plusMonths(DateConstants.ADD_ONE_MONTH_FROM_CURRENT_MONTH)
                    .atDay(DateConstants.FIRST_DAY_OF_THE_MONTH))
            .stream()
            .collect(Collectors.toMap(GoalTotal::goalId, GoalTotal::total));

    return goals.stream()
        .map(g -> {
          SavingsGoalsDto dto =
              withProgress(savingsGoalsMapper.toDto(g), totals.getOrDefault(g.getId(), 0L));
          dto.setAddedThisMonth(added.getOrDefault(g.getId(), 0L));
          return dto;
        })
        .toList();
  }

  @Override
  public void deleteSavingsGoals(UUID goalId, UUID userId) {
    SavingsGoal goal = getSavingsGoalByIdAndUserId(goalId, userId);
    goal.setDeletedAt(Instant.now());
    savingsGoalRepository.save(goal);
    log.info("Deleted savings goal. goalId={}, userId={}", goalId, userId);
  }

  @Override
  public ContributionResult createContribution(UUID goalId, SavingsContributionDto dto) {
    User user = dto.getUser();
    SavingsGoal goal = getSavingsGoalByIdAndUserId(goalId, user.getId());
    if (dto.getAmount() > availableBalance(dto.getUser().getId())) {
      throw new UnsupportedActionException("Insufficient available balance");
    }
    SavingsContribution contribution = new SavingsContribution();
    contribution.setGoal(goal);
    contribution.setUser(user);
    contribution.setAmount(dto.getAmount());
    contribution.setNote(dto.getNote());
    contribution.setContributedAt(DateUtil.getTodayDate());
    contribution.setContributedBy(user.getEmail());
    SavingsContribution saved = savingsContributionRepository.save(contribution);
    log.info(
        "Created contribution. contributionId={}, goalId={}, userId={}",
        saved.getId(),
        goalId,
        user.getId());
    return new ContributionResult(
        savingsContributionMapper.toDto(saved), refreshGoalProgress(goal));
  }

  @Override
  public ContributionResult updateContribution(
      UUID goalId, UUID contributionId, SavingsContributionDto dto) {
    UUID userId = dto.getUser().getId();
    SavingsGoal goal = getSavingsGoalByIdAndUserId(goalId, userId);
    SavingsContribution contribution = getSavingsContributionByIdAndGoalId(contributionId, goalId);

    savingsContributionMapper.updateEntity(dto, contribution);
    SavingsContribution saved = savingsContributionRepository.save(contribution);
    log.info(
        "Updated contribution. contributionId={}, goalId={}, userId={}",
        contributionId,
        goalId,
        userId);
    return new ContributionResult(
        savingsContributionMapper.toDto(saved), refreshGoalProgress(goal));
  }

  @Override
  public SavingsGoalsDto deleteContribution(UUID goalId, UUID contributionId, UUID userId) {
    SavingsGoal goal = getSavingsGoalByIdAndUserId(goalId, userId);
    SavingsContribution contribution = getSavingsContributionByIdAndGoalId(contributionId, goalId);
    savingsContributionRepository.delete(contribution);
    log.info(
        "Deleted contribution. contributionId={}, goalId={}, userId={}",
        contributionId,
        goalId,
        userId);
    return refreshGoalProgress(goal);
  }

  @Override
  public List<SavingsContributionDto> listContributions(UUID goalId, UUID userId) {
    getSavingsGoalByIdAndUserId(goalId, userId);
    return savingsContributionMapper.toDtos(
        savingsContributionRepository.findByGoal_IdOrderByContributedAtDescCreatedAtDesc(goalId));
  }

  @Override
  public long sumContributions(UUID userId, YearMonth targetedYearMonth) {
    return savingsContributionRepository.sumAmountByUserAndPeriod(
        userId,
        targetedYearMonth.atDay(DateConstants.FIRST_DAY_OF_THE_MONTH),
        targetedYearMonth
            .plusMonths(DateConstants.ADD_ONE_MONTH_FROM_CURRENT_MONTH)
            .atDay(DateConstants.FIRST_DAY_OF_THE_MONTH));
  }

  @Override
  public SavingsSummary getSummary(UUID userId, YearMonth targetedYearMonth) {
    return new SavingsSummary(
        savingsContributionRepository.sumAmountByUser(userId),
        (int) savingsGoalRepository.countByUser_IdAndDeletedAtIsNull(userId),
        savingsGoalRepository.sumTargetByUser(userId),
        sumContributions(userId, targetedYearMonth));
  }

  private SavingsGoal getSavingsGoalByIdAndUserId(UUID goalId, UUID userId) {
    return savingsGoalRepository
        .findByIdAndUser_IdAndDeletedAtIsNull(goalId, userId)
        .orElseThrow(() -> new NotFoundException(GOAL_NOT_FOUND));
  }

  private SavingsContribution getSavingsContributionByIdAndGoalId(
      UUID contributionId, UUID goalId) {
    return savingsContributionRepository
        .findByIdAndGoal_Id(contributionId, goalId)
        .orElseThrow(() -> new NotFoundException(CONTRIBUTION_NOT_FOUND));
  }

  private SavingsGoalsDto refreshGoalProgress(SavingsGoal goal) {
    long current = savingsContributionRepository.sumAmountByGoalId(goal.getId());
    SavingGoalStatus next = goal.getStatus().getStatus(current, goal.getTargetAmount());
    if (next != goal.getStatus()) {
      log.info(
          "Goal status changed. goalId={}, from={}, to={}", goal.getId(), goal.getStatus(), next);
      goal.setStatus(next);
      savingsGoalRepository.save(goal);
    }
    return withProgress(savingsGoalsMapper.toDto(goal), current);
  }

  private SavingsGoalsDto withProgress(SavingsGoalsDto dto, long current) {
    long target = dto.getTargetAmount();
    long remaining = Math.max(target - current, 0L);
    double percent = Math.clamp(current * 100.0 / target, 0.0, 100.0);

    dto.setCurrentAmount(current);
    dto.setRemainingAmount(remaining);
    dto.setPercentComplete(Math.round(percent * 100.0) / 100.0);
    applyPace(dto, remaining, percent);
    return dto;
  }

  private void applyPace(SavingsGoalsDto dto, long remaining, double percent) {
    LocalDate deadline = dto.getTargetDate();
    if (deadline == null) {
      dto.setMonthlyNeeded(null);
      dto.setOnTrack(null);
      return;
    }
    if (remaining == 0) {
      dto.setMonthlyNeeded(0L);
      dto.setOnTrack(true);
      return;
    }

    LocalDate today = DateUtil.getTodayDate();
    if (!DateUtil.isAfterDate(deadline, today)) {
      dto.setMonthlyNeeded(remaining);
      dto.setOnTrack(false);
      return;
    }

    long monthsLeft = Math.max(1L, ChronoUnit.MONTHS.between(today, deadline));
    dto.setMonthlyNeeded(Math.ceilDiv(remaining, monthsLeft));

    Instant created = dto.getCreatedAt();
    LocalDate start = created == null ? today : DateUtil.toLocalDate(created);
    long totalDays = Math.max(1L, ChronoUnit.DAYS.between(start, deadline));
    long elapsedDays = ChronoUnit.DAYS.between(start, today);
    double timeElapsed = Math.clamp((double) elapsedDays / totalDays, 0.0, 1.0);
    dto.setOnTrack(percent / 100.0 >= timeElapsed);
  }

  private long availableBalance(UUID userId) {
    long income =
        transactionService.getTransactionSumByTransactionFlowType(TransactionFlow.INCOME, userId);
    long expenses =
        transactionService.getTransactionSumByTransactionFlowType(TransactionFlow.EXPENSE, userId);
    long saved = savingsContributionRepository.sumAmountByUser(userId);
    return income - expenses - saved;
  }
}
