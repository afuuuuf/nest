package nest.com.budget_app.mappers;

import java.time.Month;
import java.util.List;
import java.util.UUID;
import nest.com.budget_app.controllers.dtos.requests.BudgetEditRequest;
import nest.com.budget_app.controllers.dtos.requests.BudgetUpsertRequest;
import nest.com.budget_app.controllers.dtos.responses.BudgetListItemResponse;
import nest.com.budget_app.controllers.dtos.responses.BudgetUpsertResponse;
import nest.com.budget_app.dtos.BudgetDto;
import nest.com.budget_app.dtos.BudgetSummaryDto;
import nest.com.budget_app.entities.Budget;
import nest.com.budget_app.entities.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface BudgetMapper {
  @Mapping(target = "user", source = "user")
  @Mapping(target = "id", ignore = true)
  @Mapping(target = "createdMonth", ignore = true)
  @Mapping(target = "yearCreated", ignore = true)
  BudgetDto toDto(BudgetUpsertRequest upsertRequest, User user);

  @Mapping(target = "id", source = "id")
  @Mapping(target = "user", source = "user")
  @Mapping(target = "createdMonth", source = "editRequest.month")
  @Mapping(target = "yearCreated", source = "editRequest.year")
  BudgetDto toDto(BudgetEditRequest editRequest, User user, UUID id);

  @Mapping(target = "createdMonth", source = "month")
  @Mapping(target = "yearCreated", source = "year")
  Budget toEntity(BudgetDto budgetDto, Month month, int year);

  BudgetDto toDto(Budget budget);

  List<BudgetDto> toDtos(List<Budget> budgets);

  BudgetUpsertResponse toResp(BudgetDto budgetDto);

  BudgetListItemResponse toListItemResp(BudgetSummaryDto summary);

  List<BudgetListItemResponse> toListItemResps(List<BudgetSummaryDto> summaries);
}
