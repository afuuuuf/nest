package nest.com.budget_app.services.impl;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nest.com.budget_app.dtos.DashboardDto.CategorySpending;
import nest.com.budget_app.dtos.TransactionDto;
import nest.com.budget_app.dtos.TransactionFilter;
import nest.com.budget_app.entities.Transaction;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.TransactionFlow;
import nest.com.budget_app.exceptions.NotFoundException;
import nest.com.budget_app.mappers.TransactionMapper;
import nest.com.budget_app.repositories.TransactionRepository;
import nest.com.budget_app.repositories.specifications.TransactionSpecifications;
import nest.com.budget_app.services.TransactionService;
import nest.com.budget_app.utils.DateUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionServiceImpl implements TransactionService {

  private static final String TRANSACTION_NOT_FOUND_MESSAGE = "Transaction %s id for %s not found.";

  private final TransactionMapper transactionMapper;
  private final TransactionRepository transactionRepository;

  @Override
  public TransactionDto createTransaction(TransactionDto transactionDto) {
    log.info(
        "User {} is creating a transaction of {} flow for {} for amount of {}",
        transactionDto.getUser().getEmail(),
        transactionDto.getCategory(),
        transactionDto.getTransactionFlow(),
        transactionDto.getAmount());
    Transaction transaction = transactionMapper.toEntity(transactionDto);
    Transaction createdTransaction = transactionRepository.save(transaction);
    return transactionMapper.toDto(createdTransaction);
  }

  @Override
  public TransactionDto getTransactionDetails(UUID id, User user) {
    Transaction transaction = getTransactionByIdAndUserId(id, user);
    return transactionMapper.toDto(transaction);
  }

  @Override
  public Page<TransactionDto> getTransactions(
      UUID userId, TransactionFilter filter, int page, int size) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    return transactionRepository
        .findAll(TransactionSpecifications.from(userId, filter), pageable)
        .map(transactionMapper::toDto);
  }

  @Override
  public void deleteTransaction(UUID id, User user) {
    Transaction transaction = getTransactionByIdAndUserId(id, user);
    transaction.setDeletedAt(DateUtil.getCurrentTime().toLocalDateTime());
    transactionRepository.save(transaction);
  }

  @Override
  public long getTransactionSumByTransactionFlowType(TransactionFlow transactionFlow, UUID userId) {
    return transactionRepository.sumAllByFlow(transactionFlow, userId);
  }

  @Override
  public long getTransactionSumByTransactionFlowTypeInPeriodTime(
      TransactionFlow transactionFlow,
      UUID userId,
      Instant targetedStartDate,
      Instant targetedEndDate) {
    return transactionRepository.sumByFlow(
        transactionFlow, userId, targetedStartDate, targetedEndDate);
  }

  @Override
  public List<CategorySpending> getTransactionSumByCategory(
      UUID userId, Instant targetedStartDate, Instant targetedEndDate) {
    return transactionRepository.sumExpensesByCategory(userId, targetedStartDate, targetedEndDate);
  }

  @Override
  public long getNetCashFlow(long totalIncome, long totalExpense) {
    return totalIncome - totalExpense;
  }

  @Override
  public double getNetSavingsRate(long totalIncome, long totalExpense) {
    return totalIncome == 0 ? 0.0 : getNetCashFlow(totalIncome, totalExpense) * 100.0 / totalIncome;
  }

  @Override
  public List<TransactionDto> getRecentTransactions(UUID userId, int limit) {
    Pageable p = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt"));
    return transactionMapper.toDtos(
        transactionRepository.findByUser_IdAndDeletedAtIsNull(userId, p));
  }

  private Transaction getTransactionByIdAndUserId(UUID id, User user) {
    return transactionRepository
        .findByIdAndUser_IdAndDeletedAtIsNull(id, user.getId())
        .orElseThrow(() ->
            new NotFoundException(TRANSACTION_NOT_FOUND_MESSAGE.formatted(id, user.getUsername())));
  }
}
