package nest.com.budget_app.mappers;

import java.time.Month;
import java.util.List;
import nest.com.budget_app.controllers.dtos.requests.BudgetCreateRequest;
import nest.com.budget_app.controllers.dtos.requests.BudgetUpsertRequest;
import nest.com.budget_app.controllers.dtos.responses.BudgetUpsertResponse;
import nest.com.budget_app.dtos.BudgetDto;
import nest.com.budget_app.entities.Budget;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.Category;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface BudgetMapper {
  BudgetDto toDto(BudgetCreateRequest createRequest);

  @Mapping(target = "category", source = "category")
  @Mapping(target = "createdMonth", source = "month")
  @Mapping(target = "user", source = "user")
  BudgetDto toDto(BudgetUpsertRequest upsertRequest, User user, Category category, Month month);

  @Mapping(target = "createdMonth", source = "month")
  @Mapping(target = "yearCreated", source = "year")
  Budget toEntity(BudgetDto budgetDto, Month month, int year);

  BudgetDto toDto(Budget budget);

  List<BudgetDto> toDtos(List<Budget> budgets);

  BudgetUpsertResponse toResp(BudgetDto budgetDto);
}
