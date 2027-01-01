package nest.com.budget_app.controllers.dtos.requests;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import nest.com.budget_app.enums.SavingGoalStatus;

@Getter
@Setter
@NoArgsConstructor
public class SavingsGoalEditRequest {

  private static final String COLOR_REGEX = "^#[0-9a-fA-F]{6}$";

  @NotBlank(message = "Name should not be null")
  @Size(max = 100)
  private String name;

  @NotNull @Positive private Long targetAmount;

  private LocalDate targetDate;

  @Size(max = 50)
  private String icon;

  @Pattern(regexp = COLOR_REGEX, message = "Color must be a hex value like #1A2B3C")
  private String color;

  private SavingGoalStatus status;
}
