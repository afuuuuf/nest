package nest.com.budget_app.mappers;

import nest.com.budget_app.controllers.dtos.requests.AuthRefreshRequest;
import nest.com.budget_app.controllers.dtos.requests.AuthRegisterRequest;
import nest.com.budget_app.controllers.dtos.requests.BaseAuthRequest;
import nest.com.budget_app.dtos.AuthDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AuthMapper {

  @Mapping(target = "hashedPassword", ignore = true)
  @Mapping(target = "accessToken", ignore = true)
  @Mapping(target = "refreshToken", ignore = true)
  @Mapping(target = "tokenType", ignore = true)
  AuthDto toDto(AuthRegisterRequest request);

  AuthDto toDto(BaseAuthRequest request);

  AuthDto toDto(AuthRefreshRequest request);
}
