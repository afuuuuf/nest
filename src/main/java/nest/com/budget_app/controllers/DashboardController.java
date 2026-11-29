package nest.com.budget_app.controllers;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Month;
import java.time.YearMonth;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import nest.com.budget_app.controllers.dtos.responses.DashboardListResponse;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.mappers.DashboardMapper;
import nest.com.budget_app.services.DashboardService;
import nest.com.budget_app.utils.DateUtil;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
@Validated
public class DashboardController {

  private final DashboardService dashboardService;
  private final DashboardMapper dashboardMapper;

  @GetMapping
  public DashboardListResponse getDashboard(
      @AuthenticationPrincipal User user,
      @RequestParam(required = false) @Min(2000) @Max(2100) Integer year,
      @RequestParam(required = false) Month month) {
    YearMonth targetedYearMonth =
        (year != null && month != null)
            ? YearMonth.of(year, month)
            : DateUtil.getCurrentYearMonth();
    return Optional.of(user)
        .map(User::getId)
        .map(userId -> dashboardService.getDashboardDetails(userId, targetedYearMonth))
        .map(dashboardMapper::toResp)
        .orElseThrow();
  }
}
