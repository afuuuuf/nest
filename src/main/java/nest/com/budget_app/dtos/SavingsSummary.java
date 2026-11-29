package nest.com.budget_app.dtos;

public record SavingsSummary(
    long totalSaved, int goalCount, long combinedTarget, long addedThisMonth) {}
