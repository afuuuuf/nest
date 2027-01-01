package nest.com.budget_app.controllers.dtos.requests;

import jakarta.validation.constraints.Future;
import java.time.LocalDate;

public class SavingsGoalCreateRequest extends SavingsGoalUpsertRequest {
  @Override
  @Future(message = "Target date must be in the future")
  public LocalDate getTargetDate() {
    return super.getTargetDate();
  }
}
