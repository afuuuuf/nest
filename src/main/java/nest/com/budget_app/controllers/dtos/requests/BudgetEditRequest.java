package nest.com.budget_app.controllers.dtos.requests;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Month;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class BudgetEditRequest extends BudgetUpsertRequest {

  @Min(2000)
  @Max(2100)
  private Integer year;

  @NotNull private Month month;
}
