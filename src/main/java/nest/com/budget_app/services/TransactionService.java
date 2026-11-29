package nest.com.budget_app.services;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import nest.com.budget_app.dtos.DashboardDto.CategorySpending;
import nest.com.budget_app.dtos.TransactionDto;
import nest.com.budget_app.dtos.TransactionFilter;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.TransactionFlow;
import org.springframework.data.domain.Page;

public interface TransactionService {
  TransactionDto createTransaction(TransactionDto transactionDto);

  TransactionDto getTransactionDetails(UUID id, User user);

  Page<TransactionDto> getTransactions(UUID userId, TransactionFilter filter, int page, int size);

  void deleteTransaction(UUID id, User user);

  long getTransactionSumByTransactionFlowType(TransactionFlow transactionFlow, UUID userId);

  long getTransactionSumByTransactionFlowTypeInPeriodTime(
      TransactionFlow transactionFlow,
      UUID userId,
      Instant targetedStartDate,
      Instant targetedEndDate);

  List<CategorySpending> getTransactionSumByCategory(
      UUID userId, Instant targetedStartDate, Instant targetedEndDate);

  long getNetCashFlow(long totalIncome, long totalExpense);

  double getNetSavingsRate(long totalIncome, long totalExpense);

  List<TransactionDto> getRecentTransactions(UUID userId, int limit);
}
