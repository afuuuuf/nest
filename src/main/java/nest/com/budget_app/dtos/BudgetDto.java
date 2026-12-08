package nest.com.budget_app.dtos;

import java.time.Month;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.enums.Category;

@Getter
@Setter
public class BudgetDto {
  private UUID id;
  private User user;
  private Category category;
  private BudgetCycle budgetCycle;
  private Long amount;
  private Month createdMonth;
  private Integer yearCreated;
}
