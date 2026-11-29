package nest.com.budget_app.mappers;

import nest.com.budget_app.controllers.dtos.responses.DashboardListResponse;
import nest.com.budget_app.dtos.DashboardDto;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface DashboardMapper {
  DashboardListResponse toResp(DashboardDto dashboardDto);
}
