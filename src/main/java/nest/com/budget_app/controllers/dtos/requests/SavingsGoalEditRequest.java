package nest.com.budget_app.controllers.dtos.requests;

import lombok.Getter;
import lombok.Setter;
import nest.com.budget_app.enums.SavingGoalStatus;

@Getter
@Setter
public class SavingsGoalEditRequest extends SavingsGoalUpsertRequest {

  private SavingGoalStatus status;
}
