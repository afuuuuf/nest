package nest.com.budget_app.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StatusGoalTest {

  @Test
  void completesGoalWhenContributionsReachTarget() {
    assertEquals(SavingGoalStatus.COMPLETED, SavingGoalStatus.ACTIVE.getStatus(10_000L, 10_000L));
  }

  @Test
  void reactivatesCompletedGoalWhenContributionsDropBelowTarget() {
    assertEquals(SavingGoalStatus.ACTIVE, SavingGoalStatus.COMPLETED.getStatus(9_999L, 10_000L));
  }

  @Test
  void preservesOnHoldStatusWhileGoalIsIncomplete() {
    assertEquals(SavingGoalStatus.ON_HOLD, SavingGoalStatus.ON_HOLD.getStatus(5_000L, 10_000L));
  }
}
