package nest.com.budget_app.mappers;

import java.util.List;
import nest.com.budget_app.controllers.dtos.requests.SavingsGoalCreateRequest;
import nest.com.budget_app.controllers.dtos.requests.SavingsGoalEditRequest;
import nest.com.budget_app.controllers.dtos.responses.SavingsGoalListResponse;
import nest.com.budget_app.controllers.dtos.responses.SavingsGoalResponse;
import nest.com.budget_app.dtos.SavingsGoalsDto;
import nest.com.budget_app.entities.SavingsGoal;
import nest.com.budget_app.entities.User;
import org.mapstruct.*;

@Mapper(componentModel = "spring")
public interface SavingsGoalsMapper {

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "createdAt", ignore = true)
  @Mapping(target = "updatedAt", ignore = true)
  @Mapping(target = "currentAmount", ignore = true)
  @Mapping(target = "remainingAmount", ignore = true)
  @Mapping(target = "percentComplete", ignore = true)
  @Mapping(target = "monthlyNeeded", ignore = true)
  @Mapping(target = "onTrack", ignore = true)
  @Mapping(target = "status", ignore = true)
  @Mapping(target = "addedThisMonth", ignore = true)
  @Mapping(target = "user", source = "user")
  SavingsGoalsDto toDto(SavingsGoalCreateRequest savingsGoalCreateRequest, User user);

  SavingsGoal toEntity(SavingsGoalsDto savingsGoalsDto);

  SavingsGoalsDto toDto(SavingsGoal savingsGoal);

  SavingsGoalResponse toResp(SavingsGoalsDto savingsGoalsDto);

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "createdAt", ignore = true)
  @Mapping(target = "updatedAt", ignore = true)
  @Mapping(target = "user", source = "user")
  SavingsGoalsDto toDto(SavingsGoalEditRequest request, User user);

  @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
  @Mapping(target = "id", ignore = true)
  @Mapping(target = "user", ignore = true)
  @Mapping(target = "status", ignore = true)
  void updateEntity(SavingsGoalsDto changes, @MappingTarget SavingsGoal goal);

  default SavingsGoalListResponse toListResp(List<SavingsGoalsDto> dtos) {
    return new SavingsGoalListResponse(dtos.stream().map(this::toResp).toList());
  }
}
