package nest.com.budget_app.controllers.dtos.requests;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.enums.Category;

@Getter
@Setter
@NoArgsConstructor
public class BudgetUpsertRequest {

  @NotNull(message = "Wrong enum value")
  private BudgetCycle budgetCycle;

  @NotNull(message = "Category must be not null")
  private Category category;

  @NotNull(message = "Amount must be not null")
  @Positive
  private Long amount;
}
