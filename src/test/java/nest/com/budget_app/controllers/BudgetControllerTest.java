package nest.com.budget_app.controllers;

import static nest.com.budget_app.enums.BudgetCycle.MONTHLY;
import static nest.com.budget_app.enums.Category.FOOD;
import static nest.com.budget_app.enums.Category.RENT;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Month;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import nest.com.budget_app.dtos.BudgetDto;
import nest.com.budget_app.dtos.BudgetSummaryDto;
import nest.com.budget_app.enums.BudgetCycle;
import nest.com.budget_app.mappers.BudgetMapper;
import nest.com.budget_app.services.BudgetService;
import nest.com.budget_app.utils.DateUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;

class BudgetControllerTest extends BaseControllerTest {

  private static final String BUDGET_ENDPOINT = "/budgets";
  private static final String BUDGET_ENDPOINT_WITH_ID_SUFFIX = BUDGET_ENDPOINT + "/";
  private static final String BUDGET_JSON =
      """
      {
        "id": "%s",
        "budget_cycle": "MONTHLY",
        "category": "FOOD",
        "amount": 50000,
        "created_month": "MARCH",
        "year_created": 2026
      }
      """
          .formatted(ENTITY_ID);

  @Mock private BudgetService budgetService;

  @BeforeEach
  void setUp() {
    mockMvc =
        buildMockMvc(new BudgetController(budgetService, Mappers.getMapper(BudgetMapper.class)));
  }

  // ───────── POST /budgets ─────────

  @Test
  void createBudget_ShouldReturn201WithTheBudget() throws Exception {
    when(budgetService.createBudget(any(BudgetDto.class))).thenReturn(buildBudgetDto());

    MockHttpServletResponse response = performPost(BUDGET_ENDPOINT, validCreateBody());

    assertStatus(HttpStatus.CREATED, response);
    assertJson(BUDGET_JSON, response);
  }

  @Test
  void createBudget_ShouldPassTheRequestAndTheSignedInUserToTheService() throws Exception {
    when(budgetService.createBudget(any(BudgetDto.class))).thenReturn(buildBudgetDto());

    performPost(BUDGET_ENDPOINT, validCreateBody());

    ArgumentCaptor<BudgetDto> captor = ArgumentCaptor.forClass(BudgetDto.class);
    verify(budgetService).createBudget(captor.capture());
    BudgetDto dto = captor.getValue();
    assertAll(
        () -> assertSame(user, dto.getUser()),
        () -> assertEquals(FOOD, dto.getCategory()),
        () -> assertEquals(MONTHLY, dto.getBudgetCycle()),
        () -> assertEquals(50_000L, dto.getAmount()),
        () -> assertNull(dto.getId()),
        () -> assertNull(dto.getCreatedMonth()),
        () -> assertNull(dto.getYearCreated()));
  }

  @ParameterizedTest
  @MethodSource("invalidCreateBodies")
  void createBudget_ShouldReturn400ForEveryInvalidField(
      Map<String, Object> body, List<String> expectedFields) throws Exception {
    assertValidationFields(performPost(BUDGET_ENDPOINT, body), expectedFields);

    verifyNoInteractions(budgetService);
  }

  @ParameterizedTest
  @MethodSource("bodiesWithUnknownEnumValues")
  void createBudget_ShouldReturn400ForAnUnknownEnumValue(Map<String, Object> body, String value)
      throws Exception {
    assertBadRequestStartingWith(
        "Invalid value '" + value + "'", performPost(BUDGET_ENDPOINT, body));

    verifyNoInteractions(budgetService);
  }

  @Test
  void createBudget_ShouldReturn400ForAnUnknownField() throws Exception {
    assertError(
        HttpStatus.BAD_REQUEST,
        "Unrecognized field 'unexpected_field'",
        performPost(BUDGET_ENDPOINT, with(validCreateBody(), "unexpected_field", 1)));
  }

  @ParameterizedTest
  @MethodSource("brokenBodies")
  void createBudget_ShouldReturn400ForABodyThatIsNotJson(String body) throws Exception {
    assertBadRequest(performPost(BUDGET_ENDPOINT, body));

    verifyNoInteractions(budgetService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void createBudget_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(budgetService.createBudget(any(BudgetDto.class))).thenThrow(failure);

    assertError(status, message, performPost(BUDGET_ENDPOINT, validCreateBody()));
  }

  // ───────── PUT /budgets/{id} ─────────

  @Test
  void editBudget_ShouldReturn200WithTheBudget() throws Exception {
    when(budgetService.editBudget(any(BudgetDto.class))).thenReturn(buildBudgetDto());

    MockHttpServletResponse response =
        performPut(BUDGET_ENDPOINT_WITH_ID_SUFFIX + ENTITY_ID, validEditBody());

    assertStatus(HttpStatus.OK, response);
    assertJson(BUDGET_JSON, response);
  }

  @Test
  void editBudget_ShouldPassThePathIdThePeriodAndTheSignedInUserToTheService() throws Exception {
    when(budgetService.editBudget(any(BudgetDto.class))).thenReturn(buildBudgetDto());

    performPut(BUDGET_ENDPOINT_WITH_ID_SUFFIX + ENTITY_ID, validEditBody());

    ArgumentCaptor<BudgetDto> captor = ArgumentCaptor.forClass(BudgetDto.class);
    verify(budgetService).editBudget(captor.capture());
    BudgetDto dto = captor.getValue();
    assertAll(
        () -> assertEquals(ENTITY_ID, dto.getId()),
        () -> assertSame(user, dto.getUser()),
        () -> assertEquals(FOOD, dto.getCategory()),
        () -> assertEquals(MONTHLY, dto.getBudgetCycle()),
        () -> assertEquals(50_000L, dto.getAmount()),
        () -> assertEquals(Month.MARCH, dto.getCreatedMonth()),
        () -> assertEquals(2026, dto.getYearCreated()));
  }

  @Test
  void editBudget_ShouldAcceptARequestWithoutAPeriod() throws Exception {
    when(budgetService.editBudget(any(BudgetDto.class))).thenReturn(buildBudgetDto());

    MockHttpServletResponse response =
        performPut(
            BUDGET_ENDPOINT_WITH_ID_SUFFIX + ENTITY_ID, without(validEditBody(), "year", "month"));

    assertStatus(HttpStatus.OK, response);
    ArgumentCaptor<BudgetDto> captor = ArgumentCaptor.forClass(BudgetDto.class);
    verify(budgetService).editBudget(captor.capture());
    assertAll(
        () -> assertNull(captor.getValue().getCreatedMonth()),
        () -> assertNull(captor.getValue().getYearCreated()));
  }

  @ParameterizedTest
  @MethodSource("invalidEditBodies")
  void editBudget_ShouldReturn400ForEveryInvalidField(
      Map<String, Object> body, List<String> expectedFields) throws Exception {
    assertValidationFields(
        performPut(BUDGET_ENDPOINT_WITH_ID_SUFFIX + ENTITY_ID, body), expectedFields);

    verifyNoInteractions(budgetService);
  }

  @Test
  void editBudget_ShouldReturn400ForAnUnknownMonth() throws Exception {
    assertBadRequestStartingWith(
        "Invalid value 'SMARCH'",
        performPut(
            BUDGET_ENDPOINT_WITH_ID_SUFFIX + ENTITY_ID, with(validEditBody(), "month", "SMARCH")));
  }

  @Test
  void editBudget_ShouldReturn400ForAnIdThatIsNotAUuid() throws Exception {
    assertError(
        HttpStatus.BAD_REQUEST,
        "Invalid path value: 'not-a-uuid'",
        performPut("/budgets/not-a-uuid", validEditBody()));

    verifyNoInteractions(budgetService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void editBudget_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(budgetService.editBudget(any(BudgetDto.class))).thenThrow(failure);

    assertError(
        status, message, performPut(BUDGET_ENDPOINT_WITH_ID_SUFFIX + ENTITY_ID, validEditBody()));
  }

  // ───────── GET /budgets ─────────

  @Test
  void getBudgets_ShouldReturn200WithTheBudgetsOfThePeriod() throws Exception {
    when(budgetService.getBudgetsList(eq(USER_ID), any(YearMonth.class)))
        .thenReturn(
            List.of(
                new BudgetSummaryDto(
                    ENTITY_ID, MONTHLY, FOOD, 50_000, 12_000, 38_000, Month.MARCH, 2026),
                new BudgetSummaryDto(
                    OTHER_ENTITY_ID,
                    BudgetCycle.YEARLY,
                    RENT,
                    90_000,
                    100_000,
                    -10_000,
                    Month.MARCH,
                    2026)));

    MockHttpServletResponse response = performGet("/budgets?year=2026&month=MARCH");

    assertStatus(HttpStatus.OK, response);
    assertJson(
        """
        {
          "items": [
            {
              "id": "%s", "budget_cycle": "MONTHLY", "category": "FOOD",
              "amount": 50000, "spent": 12000, "remaining_budget": 38000,
              "created_month": "MARCH", "year_created": 2026
            },
            {
              "id": "%s", "budget_cycle": "YEARLY", "category": "RENT",
              "amount": 90000, "spent": 100000, "remaining_budget": -10000,
              "created_month": "MARCH", "year_created": 2026
            }
          ]
        }
        """
            .formatted(ENTITY_ID, OTHER_ENTITY_ID),
        response);
  }

  @Test
  void getBudgets_ShouldReturn200WithAnEmptyListWhenThereAreNoBudgets() throws Exception {
    when(budgetService.getBudgetsList(eq(USER_ID), any(YearMonth.class))).thenReturn(List.of());

    MockHttpServletResponse response = performGet(BUDGET_ENDPOINT);

    assertStatus(HttpStatus.OK, response);
    assertJson("{\"items\": []}", response);
  }

  @ParameterizedTest
  @MethodSource("periodQueries")
  void getBudgets_ShouldAskForTheRequestedPeriodOrTheCurrentMonth(String query, YearMonth expected)
      throws Exception {
    when(budgetService.getBudgetsList(eq(USER_ID), any(YearMonth.class))).thenReturn(List.of());
    YearMonth before = DateUtil.getCurrentYearMonth();

    MockHttpServletResponse response = performGet(BUDGET_ENDPOINT + query);

    YearMonth after = DateUtil.getCurrentYearMonth();
    assertStatus(HttpStatus.OK, response);
    ArgumentCaptor<YearMonth> period = ArgumentCaptor.forClass(YearMonth.class);
    verify(budgetService).getBudgetsList(eq(USER_ID), period.capture());
    assertPeriod(period.getValue(), expected, before, after);
  }

  @ParameterizedTest
  @MethodSource("invalidPeriodQueries")
  void getBudgets_ShouldReturn400ForAnInvalidPeriod(String query, String message) throws Exception {
    assertError(HttpStatus.BAD_REQUEST, message, performGet(BUDGET_ENDPOINT + query));

    verifyNoInteractions(budgetService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void getBudgets_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(budgetService.getBudgetsList(eq(USER_ID), any(YearMonth.class))).thenThrow(failure);

    assertError(status, message, performGet(BUDGET_ENDPOINT));
  }

  // ───────── GET /budgets/{id} ─────────

  @Test
  void getBudgetDetails_ShouldReturn200WithTheBudget() throws Exception {
    when(budgetService.getBudgetDetails(ENTITY_ID, USER_ID)).thenReturn(buildBudgetDto());

    MockHttpServletResponse response = performGet(BUDGET_ENDPOINT_WITH_ID_SUFFIX + ENTITY_ID);

    assertStatus(HttpStatus.OK, response);
    assertJson(BUDGET_JSON, response);
  }

  @ParameterizedTest
  @ValueSource(strings = {"not-a-uuid", "123", "0190a1b2-0000-7000-8000"})
  void getBudgetDetails_ShouldReturn400ForAnIdThatIsNotAUuid(String id) throws Exception {
    assertError(
        HttpStatus.BAD_REQUEST,
        "Invalid path value: '" + id + "'",
        performGet(BUDGET_ENDPOINT_WITH_ID_SUFFIX + id));

    verifyNoInteractions(budgetService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void getBudgetDetails_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(budgetService.getBudgetDetails(any(UUID.class), eq(USER_ID))).thenThrow(failure);

    assertError(status, message, performGet(BUDGET_ENDPOINT_WITH_ID_SUFFIX + ENTITY_ID));
  }

  @Test
  void budgets_ShouldNotSupportDeleting() throws Exception {
    assertStatus(
        HttpStatus.METHOD_NOT_ALLOWED, performDelete(BUDGET_ENDPOINT_WITH_ID_SUFFIX + ENTITY_ID));
  }

  // ───────── helpers ─────────

  private BudgetDto buildBudgetDto() {
    BudgetDto dto = new BudgetDto();
    dto.setId(ENTITY_ID);
    dto.setUser(user);
    dto.setCategory(FOOD);
    dto.setBudgetCycle(MONTHLY);
    dto.setAmount(50_000L);
    dto.setCreatedMonth(Month.MARCH);
    dto.setYearCreated(2026);
    return dto;
  }

  private static Map<String, Object> validCreateBody() {
    return Map.of("budget_cycle", "MONTHLY", "category", "FOOD", "amount", 50_000);
  }

  private static Stream<Arguments> invalidCreateBodies() {
    Map<String, Object> valid = validCreateBody();
    return Stream.of(
        Arguments.of(Map.of(), List.of("budget_cycle", "category", "amount")),
        Arguments.of(without(valid, "budget_cycle"), List.of("budget_cycle")),
        Arguments.of(without(valid, "category"), List.of("category")),
        Arguments.of(without(valid, "amount"), List.of("amount")),
        Arguments.of(with(valid, "amount", 0), List.of("amount")),
        Arguments.of(with(valid, "amount", -100), List.of("amount")));
  }

  private static Map<String, Object> validEditBody() {
    return with(validCreateBody(), "year", 2026, "month", "MARCH");
  }

  private static Stream<Arguments> invalidEditBodies() {
    Map<String, Object> valid = validEditBody();
    return Stream.of(
        Arguments.of(Map.of(), List.of("budget_cycle", "category", "amount")),
        Arguments.of(with(valid, "amount", 0), List.of("amount")),
        Arguments.of(without(valid, "category"), List.of("category")),
        Arguments.of(with(valid, "year", 1999), List.of("year")),
        Arguments.of(with(valid, "year", 2101), List.of("year")),
        Arguments.of(with(valid, "amount", -1, "year", 1), List.of("amount", "year")));
  }

  private static Stream<Arguments> bodiesWithUnknownEnumValues() {
    Map<String, Object> valid = validCreateBody();
    return Stream.of(
        Arguments.of(with(valid, "budget_cycle", "DAILY"), "DAILY"),
        Arguments.of(with(valid, "category", "NOPE"), "NOPE"));
  }
}
