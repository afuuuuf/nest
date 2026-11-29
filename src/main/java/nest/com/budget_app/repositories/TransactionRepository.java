package nest.com.budget_app.repositories;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nest.com.budget_app.dtos.DashboardDto.CategorySpending;
import nest.com.budget_app.entities.Transaction;
import nest.com.budget_app.enums.TransactionFlow;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository
    extends JpaRepository<Transaction, UUID>, JpaSpecificationExecutor<Transaction> {
  List<Transaction> findByUser_IdAndDeletedAtIsNull(UUID userId, Pageable pageable);

  Optional<Transaction> findByIdAndUser_IdAndDeletedAtIsNull(UUID id, UUID userId);

  @Query(
      """
      SELECT COALESCE(SUM(t.amount), 0L)
      FROM Transaction t
      WHERE t.transactionFlow = :flow
        AND t.deletedAt IS NULL
        AND t.user.id = :userId
        AND t.createdAt >= :start AND t.createdAt < :end
      """)
  long sumByFlow(
      @Param("flow") TransactionFlow flow,
      @Param("userId") UUID userId,
      Instant start,
      Instant end);

  @Query(
      """
      SELECT new nest.com.budget_app.dtos.DashboardDto$CategorySpending(t.category, SUM(t.amount))
      FROM Transaction t
      WHERE t.transactionFlow = :flow
        AND t.deletedAt IS NULL
        AND t.user.id = :userId
        AND t.createdAt >= :start AND t.createdAt < :end
      GROUP BY t.category
      """)
  List<CategorySpending> sumByCategory(
      @Param("flow") TransactionFlow flow,
      @Param("userId") UUID userId,
      @Param("start") Instant start,
      @Param("end") Instant end);

  default List<CategorySpending> sumExpensesByCategory(UUID userId, Instant start, Instant end) {
    return sumByCategory(TransactionFlow.EXPENSE, userId, start, end);
  }

  @Query(
      """
      SELECT COALESCE(SUM(t.amount), 0L) FROM Transaction t
      WHERE t.transactionFlow = :flow AND t.deletedAt IS NULL AND t.user.id = :userId
      """)
  long sumAllByFlow(@Param("flow") TransactionFlow flow, @Param("userId") UUID userId);
}
