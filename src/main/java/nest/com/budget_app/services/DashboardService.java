package nest.com.budget_app.services;

import java.time.YearMonth;
import java.util.UUID;
import nest.com.budget_app.dtos.DashboardDto;

public interface DashboardService {
  DashboardDto getDashboardDetails(UUID userId, YearMonth targetedYearMonth);
}
