package nest.com.budget_app.services;

import static org.assertj.core.api.Assertions.assertThat;

import nest.com.budget_app.enums.SavingGoalStatus;
import org.junit.jupiter.api.Test;

class SavingGoalStatusTest {

  @Test
  void completesGoalWhenContributionsReachTarget() {
    assertThat(SavingGoalStatus.ACTIVE.getStatus(10_000L, 10_000L))
        .isEqualTo(SavingGoalStatus.COMPLETED);
  }

  @Test
  void reactivatesCompletedGoalWhenContributionsDropBelowTarget() {
    assertThat(SavingGoalStatus.COMPLETED.getStatus(9_999L, 10_000L))
        .isEqualTo(SavingGoalStatus.ACTIVE);
  }

  @Test
  void preservesOnHoldStatusWhileGoalIsIncomplete() {
    assertThat(SavingGoalStatus.ON_HOLD.getStatus(5_000L, 10_000L))
        .isEqualTo(SavingGoalStatus.ON_HOLD);
  }
}
