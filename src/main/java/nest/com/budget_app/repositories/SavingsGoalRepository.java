package nest.com.budget_app.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nest.com.budget_app.entities.SavingsGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, UUID> {

  List<SavingsGoal> findByUser_IdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID userId);

  Optional<SavingsGoal> findByIdAndUser_IdAndDeletedAtIsNull(UUID id, UUID userId);

  long countByUser_IdAndDeletedAtIsNull(UUID userId);

  @Query(
      "SELECT COALESCE(SUM(g.targetAmount), 0L) FROM SavingsGoal g WHERE g.user.id = :userId AND g.deletedAt IS NULL")
  long sumTargetByUser(@Param("userId") UUID userId);
}
