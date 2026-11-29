package nest.com.budget_app.dtos;

import java.time.Instant;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.enums.TransactionFlow;

public record TransactionFilter(
    TransactionFlow flow, Category category, Instant from, Instant to, String q) {}
