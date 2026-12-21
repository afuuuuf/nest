package nest.com.budget_app.controllers;

import static nest.com.budget_app.enums.Category.FOOD;
import static nest.com.budget_app.enums.Category.SALARY;
import static nest.com.budget_app.enums.TransactionFlow.EXPENSE;
import static nest.com.budget_app.enums.TransactionFlow.INCOME;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import nest.com.budget_app.dtos.TransactionDto;
import nest.com.budget_app.dtos.TransactionFilter;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.enums.TransactionFlow;
import nest.com.budget_app.mappers.TransactionMapper;
import nest.com.budget_app.services.TransactionService;
import nest.com.budget_app.utils.DateUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;

class TransactionControllerTest extends BaseControllerTest {

  private static final String TRANSACTION_ENDPOINT = "/transactions";
  private static final String TRANSACTION_ENDPOINT_WITH_ID_DETAIL = TRANSACTION_ENDPOINT + "/";
  private static final String TRANSACTION_JSON =
      """
      {
        "id": "%s",
        "description": "Lunch at the mall",
        "amount": 1250,
        "category": "FOOD",
        "transaction_flow": "EXPENSE",
        "created_at": "2026-03-01T08:00:00Z",
        "updated_at": "2026-03-02T09:30:00Z"
      }
      """
          .formatted(ENTITY_ID);

  @Mock private TransactionService transactionService;

  @BeforeEach
  void setUp() {
    mockMvc =
        buildMockMvc(
            new TransactionController(
                transactionService, Mappers.getMapper(TransactionMapper.class)));
  }

  // ───────── POST /transactions ─────────

  @Test
  void createTransaction_ShouldReturn201WithTheTransaction() throws Exception {
    when(transactionService.createTransaction(any(TransactionDto.class)))
        .thenReturn(buildTransactionDto());

    MockHttpServletResponse response = performPost(TRANSACTION_ENDPOINT, validBody());

    assertStatus(HttpStatus.CREATED, response);
    assertJson(TRANSACTION_JSON, response);
  }

  @Test
  void createTransaction_ShouldPassTheRequestAndTheSignedInUserToTheService() throws Exception {
    when(transactionService.createTransaction(any(TransactionDto.class)))
        .thenReturn(buildTransactionDto());

    performPost(TRANSACTION_ENDPOINT, validBody());

    ArgumentCaptor<TransactionDto> captor = ArgumentCaptor.forClass(TransactionDto.class);
    verify(transactionService).createTransaction(captor.capture());
    TransactionDto dto = captor.getValue();
    assertAll(
        () -> assertSame(user, dto.getUser()),
        () -> assertEquals("Lunch at the mall", dto.getDescription()),
        () -> assertEquals(1_250L, dto.getAmount()),
        () -> assertEquals(FOOD, dto.getCategory()),
        () -> assertEquals(EXPENSE, dto.getTransactionFlow()),
        () -> assertNull(dto.getId()));
  }

  @ParameterizedTest
  @MethodSource("invalidBodies")
  void createTransaction_ShouldReturn400ForEveryInvalidField(
      Map<String, Object> body, List<String> expectedFields) throws Exception {
    assertValidationFields(performPost(TRANSACTION_ENDPOINT, body), expectedFields);

    verifyNoInteractions(transactionService);
  }

  @ParameterizedTest
  @MethodSource("bodiesWithUnreadableValues")
  void createTransaction_ShouldReturn400ForAnUnknownEnumValue(
      Map<String, Object> body, String value) throws Exception {
    assertBadRequestStartingWith(
        "Invalid value '" + value + "'", performPost(TRANSACTION_ENDPOINT, body));

    verifyNoInteractions(transactionService);
  }

  @Test
  void createTransaction_ShouldReturn400ForAnUnknownField() throws Exception {
    assertError(
        HttpStatus.BAD_REQUEST,
        "Unrecognized field 'unexpected_field'",
        performPost(TRANSACTION_ENDPOINT, with(validBody(), "unexpected_field", 1)));
  }

  @ParameterizedTest
  @MethodSource("brokenBodies")
  void createTransaction_ShouldReturn400ForABodyThatIsNotJson(String body) throws Exception {
    assertBadRequest(performPost(TRANSACTION_ENDPOINT, body));

    verifyNoInteractions(transactionService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void createTransaction_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(transactionService.createTransaction(any(TransactionDto.class))).thenThrow(failure);

    assertError(status, message, performPost(TRANSACTION_ENDPOINT, validBody()));
  }

  // ───────── GET /transactions/{id} ─────────

  @Test
  void getTransactionDetails_ShouldReturn200WithTheTransaction() throws Exception {
    when(transactionService.getTransactionDetails(ENTITY_ID, user))
        .thenReturn(buildTransactionDto());

    MockHttpServletResponse response = performGet(TRANSACTION_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID);

    assertStatus(HttpStatus.OK, response);
    assertJson(TRANSACTION_JSON, response);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void getTransactionDetails_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(transactionService.getTransactionDetails(any(UUID.class), any(User.class)))
        .thenThrow(failure);

    assertError(status, message, performGet(TRANSACTION_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID));
  }

  // ───────── GET /transactions ─────────

  @Test
  void getTransactions_ShouldReturn200WithAPageOfTransactions() throws Exception {
    TransactionDto income = buildTransactionDto();
    income.setId(OTHER_ENTITY_ID);
    income.setDescription("March salary");
    income.setAmount(300_000);
    income.setCategory(SALARY);
    income.setTransactionFlow(INCOME);
    Page<TransactionDto> page =
        new PageImpl<>(List.of(buildTransactionDto(), income), PageRequest.of(0, 20), 2);
    when(transactionService.getTransactions(
            eq(USER_ID), any(TransactionFilter.class), anyInt(), anyInt()))
        .thenReturn(page);

    MockHttpServletResponse response = performGet(TRANSACTION_ENDPOINT);

    assertStatus(HttpStatus.OK, response);
    assertJson(
        """
        {
          "items": [
            %s,
            {
              "id": "%s",
              "description": "March salary",
              "amount": 300000,
              "category": "SALARY",
              "transaction_flow": "INCOME",
              "created_at": "2026-03-01T08:00:00Z",
              "updated_at": "2026-03-02T09:30:00Z"
            }
          ],
          "total": 2,
          "page": 0,
          "size": 20
        }
        """
            .formatted(TRANSACTION_JSON, OTHER_ENTITY_ID),
        response);
  }

  @Test
  void getTransactions_ShouldReportTheTotalAcrossAllPages() throws Exception {
    Page<TransactionDto> secondPage =
        new PageImpl<>(List.of(buildTransactionDto()), PageRequest.of(1, 1), 5);
    when(transactionService.getTransactions(
            eq(USER_ID), any(TransactionFilter.class), eq(1), eq(1)))
        .thenReturn(secondPage);

    MockHttpServletResponse response = performGet("/transactions?page=1&size=1");

    assertStatus(HttpStatus.OK, response);
    assertJson(
        "{\"items\": [%s], \"total\": 5, \"page\": 1, \"size\": 1}".formatted(TRANSACTION_JSON),
        response);
  }

  @Test
  void getTransactions_ShouldReturn200WithAnEmptyPage() throws Exception {
    when(transactionService.getTransactions(
            eq(USER_ID), any(TransactionFilter.class), anyInt(), anyInt()))
        .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

    MockHttpServletResponse response = performGet(TRANSACTION_ENDPOINT);

    assertStatus(HttpStatus.OK, response);
    assertJson("{\"items\": [], \"total\": 0, \"page\": 0, \"size\": 20}", response);
  }

  @ParameterizedTest
  @MethodSource("listQueries")
  void getTransactions_ShouldPassTheFiltersAndPagingToTheService(
      String query,
      TransactionFlow flow,
      Category category,
      YearMonth period,
      String q,
      int page,
      int size)
      throws Exception {
    when(transactionService.getTransactions(
            eq(USER_ID), any(TransactionFilter.class), anyInt(), anyInt()))
        .thenReturn(new PageImpl<>(List.of(buildTransactionDto()), PageRequest.of(page, size), 1));

    MockHttpServletResponse response = performGet(TRANSACTION_ENDPOINT + query);

    assertStatus(HttpStatus.OK, response);
    ArgumentCaptor<TransactionFilter> filter = ArgumentCaptor.forClass(TransactionFilter.class);
    verify(transactionService).getTransactions(eq(USER_ID), filter.capture(), eq(page), eq(size));
    TransactionFilter used = filter.getValue();
    assertAll(
        () -> assertEquals(flow, used.flow()),
        () -> assertEquals(category, used.category()),
        () -> assertEquals(q, used.q()),
        () -> assertEquals(period == null ? null : DateUtil.startOfMonth(period), used.from()),
        () -> assertEquals(period == null ? null : DateUtil.endOfMonth(period), used.to()));
  }

  @ParameterizedTest
  @MethodSource("invalidListQueries")
  void getTransactions_ShouldReturn400ForAnInvalidQuery(String query, String message)
      throws Exception {
    assertError(HttpStatus.BAD_REQUEST, message, performGet(TRANSACTION_ENDPOINT + query));

    verifyNoInteractions(transactionService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void getTransactions_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(transactionService.getTransactions(
            eq(USER_ID), any(TransactionFilter.class), anyInt(), anyInt()))
        .thenThrow(failure);

    assertError(status, message, performGet(TRANSACTION_ENDPOINT));
  }

  // ───────── DELETE /transactions/{id} ─────────

  @Test
  void deleteTransaction_ShouldReturn204WithoutABody() throws Exception {
    MockHttpServletResponse response =
        performDelete(TRANSACTION_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID);

    assertStatus(HttpStatus.NO_CONTENT, response);
    assertEmptyBody(response);
    verify(transactionService).deleteTransaction(ENTITY_ID, user);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void deleteTransaction_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    doThrow(failure).when(transactionService).deleteTransaction(any(UUID.class), any(User.class));

    assertError(status, message, performDelete(TRANSACTION_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID));
  }

  @Test
  void transactions_ShouldNotSupportUpdating() throws Exception {
    assertStatus(
        HttpStatus.METHOD_NOT_ALLOWED,
        performPut(TRANSACTION_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID, validBody()));
  }

  // ───────── helpers ─────────

  private TransactionDto buildTransactionDto() {
    TransactionDto dto = new TransactionDto();
    dto.setId(ENTITY_ID);
    dto.setUser(user);
    dto.setDescription("Lunch at the mall");
    dto.setAmount(1_250);
    dto.setCategory(FOOD);
    dto.setTransactionFlow(EXPENSE);
    dto.setCreatedAt(CREATED_AT);
    dto.setUpdatedAt(UPDATED_AT);
    return dto;
  }

  private static Map<String, Object> validBody() {
    return Map.of(
        "description", "Lunch at the mall",
        "amount", 1_250,
        "category", "FOOD",
        "transaction_flow", "EXPENSE");
  }

  private static Stream<Arguments> invalidBodies() {
    Map<String, Object> valid = validBody();
    return Stream.of(
        Arguments.of(Map.of(), List.of("amount")),
        Arguments.of(with(valid, "amount", 0), List.of("amount")),
        Arguments.of(with(valid, "amount", -5), List.of("amount")),
        Arguments.of(without(valid, "amount"), List.of("amount")));
  }

  private static Stream<Arguments> bodiesWithUnreadableValues() {
    Map<String, Object> valid = validBody();
    return Stream.of(
        Arguments.of(with(valid, "category", "NOPE"), "NOPE"),
        Arguments.of(with(valid, "transaction_flow", "SIDEWAYS"), "SIDEWAYS"));
  }

  private static Stream<Arguments> listQueries() {
    return Stream.of(
        Arguments.of("", null, null, null, null, 0, 20),
        Arguments.of("?flow=EXPENSE", EXPENSE, null, null, null, 0, 20),
        Arguments.of("?flow=INCOME", INCOME, null, null, null, 0, 20),
        Arguments.of("?category=FOOD", null, FOOD, null, null, 0, 20),
        Arguments.of("?q=lunch", null, null, null, "lunch", 0, 20),
        Arguments.of("?page=2&size=5", null, null, null, null, 2, 5),
        Arguments.of("?size=1", null, null, null, null, 0, 1),
        Arguments.of("?size=100", null, null, null, null, 0, 100),
        Arguments.of("?year=2026&month=MARCH", null, null, YearMonth.of(2026, 3), null, 0, 20),
        Arguments.of("?year=2026&month=DECEMBER", null, null, YearMonth.of(2026, 12), null, 0, 20),
        Arguments.of("?year=2026", null, null, null, null, 0, 20),
        Arguments.of("?month=MARCH", null, null, null, null, 0, 20),
        Arguments.of(
            "?flow=INCOME&category=SALARY&year=2026&month=MARCH&q=pay&page=1&size=10",
            INCOME,
            SALARY,
            YearMonth.of(2026, 3),
            "pay",
            1,
            10));
  }

  private static Stream<Arguments> invalidListQueries() {
    return Stream.of(
        Arguments.of("?page=-1", "Invalid request parameter."),
        Arguments.of("?size=0", "Invalid request parameter."),
        Arguments.of("?size=101", "Invalid request parameter."),
        Arguments.of("?year=1999&month=MARCH", "Invalid request parameter."),
        Arguments.of("?year=2101&month=MARCH", "Invalid request parameter."),
        Arguments.of("?flow=SIDEWAYS", "Invalid path value: 'SIDEWAYS'"),
        Arguments.of("?category=NOPE", "Invalid path value: 'NOPE'"),
        Arguments.of("?month=NOPE", "Invalid path value: 'NOPE'"),
        Arguments.of("?page=abc", "Invalid path value: 'abc'"),
        Arguments.of("?size=abc", "Invalid path value: 'abc'"));
  }
}
