package nest.com.budget_app.dtos;

import java.util.List;

public record ValidationApiError(List<FieldErrorItem> errors) {}
