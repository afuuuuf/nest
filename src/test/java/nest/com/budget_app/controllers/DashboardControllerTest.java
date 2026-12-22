package nest.com.budget_app.controllers;

import static nest.com.budget_app.enums.Category.FOOD;
import static nest.com.budget_app.enums.Category.RENT;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import nest.com.budget_app.dtos.DashboardDto;
import nest.com.budget_app.dtos.SavingsSummary;
import nest.com.budget_app.dtos.TransactionDto;
import nest.com.budget_app.enums.TransactionFlow;
import nest.com.budget_app.mappers.DashboardMapper;
import nest.com.budget_app.services.DashboardService;
import nest.com.budget_app.utils.DateUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;

class DashboardControllerTest extends BaseControllerTest {

  private static final String DASHBOARD_ENDPOINT = "/dashboard";
  private static final String RECENT_TRANSACTION_FIELD = "recent_transaction";
  private static final UUID TRANSACTION_ID =
      UUID.fromString("11111111-1111-1111-1111-111111111111");
  private static final Instant CREATED_AT = Instant.parse("2026-03-01T08:00:00Z");

  private static final String DASHBOARD_JSON =
      """
      {
        "total_income": 300000,
        "total_expenses": 130000,
        "current_balance": 130000,
        "net_savings_rate": 56.67,
        "savings_transfers": 40000,
        "budget_overview": [
          {"category": "FOOD", "amount": 50000, "spent": 30000, "remaining_budget": 20000}
        ],
        "category_spending": [
          {"category": "FOOD", "total": 30000},
          {"category": "RENT", "total": 100000}
        ],
        "savings": {
          "total_saved": 45000,
          "goal_count": 1,
          "combined_target": 200000,
          "added_this_month": 40000
        },
        "recent_transactions": [
                  {
                    "id": "11111111-1111-1111-1111-111111111111",
                    "description": "Lunch at the mall",
                    "amount": 1250,
                    "category": "FOOD",
                    "transaction_flow": "EXPENSE",
                    "created_at": "2026-03-01T08:00:00Z",
                    "updated_at": "2026-03-01T08:00:00Z"
                  }
                ]
      }
      """;

  @Mock private DashboardService dashboardService;

  @BeforeEach
  void setUp() {
    mockMvc =
        buildMockMvc(
            new DashboardController(dashboardService, Mappers.getMapper(DashboardMapper.class)));
  }

  @Test
  void getDashboard_ShouldReturn200WithEveryField() throws Exception {
    when(dashboardService.getDashboardDetails(eq(USER_ID), any(YearMonth.class)))
        .thenReturn(buildDashboard());

    MockHttpServletResponse response = performGet(DASHBOARD_ENDPOINT + "?year=2026&month=MARCH");

    assertStatus(HttpStatus.OK, response);
    assertJson(DASHBOARD_JSON, response);
  }

  @Test
  void getDashboard_ShouldReturnEmptyListsAndZeroesForAUserWithNoActivity() throws Exception {
    DashboardDto empty =
        DashboardDto.builder()
            .budgetOverview(List.of())
            .categorySpending(List.of())
            .savings(new SavingsSummary(0, 0, 0, 0))
            .recentTransactions(List.of())
            .build();
    when(dashboardService.getDashboardDetails(eq(USER_ID), any(YearMonth.class))).thenReturn(empty);

    MockHttpServletResponse response = performGet(DASHBOARD_ENDPOINT);

    assertStatus(HttpStatus.OK, response);
    assertJson(
        """
        {
          "total_income": 0,
          "total_expenses": 0,
          "current_balance": 0,
          "net_savings_rate": 0.0,
          "savings_transfers": 0,
          "budget_overview": [],
          "category_spending": [],
          "savings": {"total_saved": 0, "goal_count": 0, "combined_target": 0, "added_this_month": 0},
          "recent_transactions": []
        }
        """,
        response);
  }

  @ParameterizedTest
  @MethodSource("periodQueries")
  void getDashboard_ShouldAskForTheRequestedPeriodOrTheCurrentMonth(
      String query, YearMonth expected) throws Exception {
    when(dashboardService.getDashboardDetails(eq(USER_ID), any(YearMonth.class)))
        .thenReturn(buildDashboard());
    YearMonth before = DateUtil.getCurrentYearMonth();

    MockHttpServletResponse response = performGet(DASHBOARD_ENDPOINT + query);

    YearMonth after = DateUtil.getCurrentYearMonth();
    assertStatus(HttpStatus.OK, response);
    ArgumentCaptor<YearMonth> period = ArgumentCaptor.forClass(YearMonth.class);
    verify(dashboardService).getDashboardDetails(eq(USER_ID), period.capture());
    assertPeriod(period.getValue(), expected, before, after);
  }

  @ParameterizedTest
  @MethodSource("invalidPeriodQueries")
  void getDashboard_ShouldReturn400ForAnInvalidPeriod(String query, String message)
      throws Exception {
    assertError(HttpStatus.BAD_REQUEST, message, performGet(DASHBOARD_ENDPOINT + query));

    verifyNoInteractions(dashboardService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void getDashboard_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(dashboardService.getDashboardDetails(eq(USER_ID), any(YearMonth.class)))
        .thenThrow(failure);

    assertError(status, message, performGet(DASHBOARD_ENDPOINT));
  }

  @Test
  void getDashboard_ShouldOnlyAnswerGet() throws Exception {
    assertStatus(HttpStatus.METHOD_NOT_ALLOWED, performPost(DASHBOARD_ENDPOINT, "{}"));
    assertStatus(HttpStatus.METHOD_NOT_ALLOWED, performDelete(DASHBOARD_ENDPOINT));
  }

  private DashboardDto buildDashboard() {
    return DashboardDto.builder()
        .totalIncome(300_000)
        .totalExpenses(130_000)
        .currentBalance(130_000)
        .netSavingsRate(56.67)
        .savingsTransfers(40_000)
        .budgetOverview(
            List.of(
                DashboardDto.BudgetOverview.builder()
                    .category(FOOD)
                    .amount(50_000)
                    .spent(30_000)
                    .remainingBudget(20_000)
                    .build()))
        .categorySpending(
            List.of(
                DashboardDto.CategorySpending.builder().category(FOOD).total(30_000).build(),
                DashboardDto.CategorySpending.builder().category(RENT).total(100_000).build()))
        .savings(new SavingsSummary(45_000, 1, 200_000, 40_000))
        .recentTransactions(List.of(buildTransaction()))
        .build();
  }

  private TransactionDto buildTransaction() {
    TransactionDto dto = new TransactionDto();
    dto.setId(TRANSACTION_ID);
    dto.setDescription("Lunch at the mall");
    dto.setAmount(1_250);
    dto.setCategory(FOOD);
    dto.setTransactionFlow(TransactionFlow.EXPENSE);
    dto.setCreatedAt(CREATED_AT);
    dto.setUpdatedAt(CREATED_AT);
    return dto;
  }
}
