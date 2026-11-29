package nest.com.budget_app.controllers.dtos.responses;

import java.util.List;

public record PageResponse<T>(List<T> items, long total, int page, int size) {}
