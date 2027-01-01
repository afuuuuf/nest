package nest.com.budget_app.controllers;

import static nest.com.budget_app.enums.SavingGoalStatus.ACTIVE;
import static nest.com.budget_app.enums.SavingGoalStatus.ON_HOLD;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import nest.com.budget_app.dtos.ContributionResult;
import nest.com.budget_app.dtos.SavingsContributionDto;
import nest.com.budget_app.dtos.SavingsGoalsDto;
import nest.com.budget_app.dtos.SavingsSummary;
import nest.com.budget_app.mappers.SavingsContributionMapper;
import nest.com.budget_app.mappers.SavingsGoalsMapper;
import nest.com.budget_app.services.SavingsService;
import nest.com.budget_app.utils.DateUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

/** */
class SavingControllerTest extends BaseControllerTest {

  private static final String SAVINGS_ENDPOINT = "/savings";
  private static final String SAVINGS_ENDPOINT_WITH_ID_DETAIL = SAVINGS_ENDPOINT + "/";
  private static final String SUMMARY_SUFFIX = "/summary";
  private static final String SAVINGS_CONTRIBUTION_ENDPOINT = "/contributions";
  private static final String SAVINGS_CONTRIBUTION_ENDPOINT_WITH_ID_DETAIL =
      SAVINGS_CONTRIBUTION_ENDPOINT + "/";
  private static final UUID CONTRIBUTION_ID =
      UUID.fromString("0190a1b2-0000-7000-8000-000000000003");
  private static final LocalDate TARGET_DATE = LocalDate.of(2099, 12, 31);

  @Mock private SavingsService savingsService;

  @BeforeEach
  void setUp() {
    SavingsGoalsMapper goalsMapper = Mappers.getMapper(SavingsGoalsMapper.class);
    SavingsContributionMapper contributionMapper =
        Mappers.getMapper(SavingsContributionMapper.class);
    ReflectionTestUtils.setField(contributionMapper, "savingsGoalsMapper", goalsMapper);
    mockMvc = buildMockMvc(new SavingController(savingsService, goalsMapper, contributionMapper));
  }

  // ───────── POST /savings ─────────

  @Test
  void createSavingsGoals_ShouldReturn201WithTheGoal() throws Exception {
    when(savingsService.createSavingsGoals(any(SavingsGoalsDto.class))).thenReturn(buildGoal());

    MockHttpServletResponse response = performPost(SAVINGS_ENDPOINT, validGoalBody());

    assertStatus(HttpStatus.CREATED, response);
    assertJson(goalJson(ENTITY_ID), response);
  }

  @Test
  void createSavingsGoals_ShouldPassTheRequestAndTheSignedInUserToTheService() throws Exception {
    when(savingsService.createSavingsGoals(any(SavingsGoalsDto.class))).thenReturn(buildGoal());

    performPost(SAVINGS_ENDPOINT, validGoalBody());

    ArgumentCaptor<SavingsGoalsDto> captor = ArgumentCaptor.forClass(SavingsGoalsDto.class);
    verify(savingsService).createSavingsGoals(captor.capture());
    SavingsGoalsDto dto = captor.getValue();
    assertAll(
        () -> assertSame(user, dto.getUser()),
        () -> assertEquals("Laptop", dto.getName()),
        () -> assertEquals(10_000L, dto.getTargetAmount()),
        () -> assertEquals(TARGET_DATE, dto.getTargetDate()),
        () -> assertEquals("laptop", dto.getIcon()),
        () -> assertEquals("#1A2B3C", dto.getColor()));
  }

  @Test
  void createSavingsGoals_ShouldAcceptAGoalWithOnlyANameAndATarget() throws Exception {
    when(savingsService.createSavingsGoals(any(SavingsGoalsDto.class))).thenReturn(buildGoal());

    MockHttpServletResponse response =
        performPost(SAVINGS_ENDPOINT, Map.of("name", "Laptop", "target_amount", 10_000));

    assertStatus(HttpStatus.CREATED, response);
  }

  @ParameterizedTest
  @MethodSource("invalidGoalBodies")
  void createSavingsGoals_ShouldReturn400ForEveryInvalidField(
      Map<String, Object> body, List<String> expectedFields) throws Exception {
    assertValidationFields(performPost(SAVINGS_ENDPOINT, body), expectedFields);

    verifyNoInteractions(savingsService);
  }

  @Test
  void createSavingsGoals_ShouldReturn400ForAnUnknownField() throws Exception {
    assertError(
        HttpStatus.BAD_REQUEST,
        "Unrecognized field 'unexpected_field'",
        performPost(SAVINGS_ENDPOINT, with(validGoalBody(), "unexpected_field", 1)));
  }

  @ParameterizedTest
  @MethodSource("brokenBodies")
  void createSavingsGoals_ShouldReturn400ForABodyThatIsNotJson(String body) throws Exception {
    assertBadRequest(performPost(SAVINGS_ENDPOINT, body));

    verifyNoInteractions(savingsService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void createSavingsGoals_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(savingsService.createSavingsGoals(any(SavingsGoalsDto.class))).thenThrow(failure);

    assertError(status, message, performPost(SAVINGS_ENDPOINT, validGoalBody()));
  }

  // ───────── PUT /savings/{id} ─────────

  @Test
  void updateSavingsGoals_ShouldReturn200WithTheGoal() throws Exception {
    when(savingsService.updateSavingsGoals(eq(ENTITY_ID), eq(USER_ID), any(SavingsGoalsDto.class)))
        .thenReturn(buildGoal());

    MockHttpServletResponse response =
        performPut(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID, validGoalBody());

    assertStatus(HttpStatus.OK, response);
    assertJson(goalJson(ENTITY_ID), response);
  }

  @Test
  void updateSavingsGoals_ShouldPassTheChangesIncludingTheStatusToTheService() throws Exception {
    when(savingsService.updateSavingsGoals(eq(ENTITY_ID), eq(USER_ID), any(SavingsGoalsDto.class)))
        .thenReturn(buildGoal());

    performPut(
        SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID, with(validGoalBody(), "status", "ON_HOLD"));

    ArgumentCaptor<SavingsGoalsDto> captor = ArgumentCaptor.forClass(SavingsGoalsDto.class);
    verify(savingsService).updateSavingsGoals(eq(ENTITY_ID), eq(USER_ID), captor.capture());
    SavingsGoalsDto changes = captor.getValue();
    assertAll(
        () -> assertEquals("Laptop", changes.getName()),
        () -> assertEquals(10_000L, changes.getTargetAmount()),
        () -> assertEquals(TARGET_DATE, changes.getTargetDate()),
        () -> assertEquals("laptop", changes.getIcon()),
        () -> assertEquals("#1A2B3C", changes.getColor()),
        () -> assertEquals(ON_HOLD, changes.getStatus()));
  }

  @ParameterizedTest
  @MethodSource("invalidGoalEditBodies")
  void updateSavingsGoals_ShouldReturn400ForEveryInvalidField(
      Map<String, Object> body, List<String> expectedFields) throws Exception {
    assertValidationFields(
        performPut(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID, body), expectedFields);

    verifyNoInteractions(savingsService);
  }

  @Test
  void updateSavingsGoals_ShouldReturn400ForAnUnknownStatus() throws Exception {
    assertBadRequestStartingWith(
        "Invalid value 'DONE'",
        performPut(
            SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID, with(validGoalBody(), "status", "DONE")));

    verifyNoInteractions(savingsService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void updateSavingsGoals_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(savingsService.updateSavingsGoals(
            any(UUID.class), eq(USER_ID), any(SavingsGoalsDto.class)))
        .thenThrow(failure);

    assertError(
        status, message, performPut(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID, validGoalBody()));
  }

  // ───────── GET /savings/{id} ─────────

  @Test
  void getSavingsGoals_ShouldReturn200WithTheGoal() throws Exception {
    when(savingsService.getSavingsGoals(ENTITY_ID, USER_ID)).thenReturn(buildGoal());

    MockHttpServletResponse response = performGet(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID);

    assertStatus(HttpStatus.OK, response);
    assertJson(goalJson(ENTITY_ID), response);
  }

  @Test
  void getSavingsGoals_ShouldReturnNullsForTheOptionalFields() throws Exception {
    SavingsGoalsDto bare = buildGoal();
    bare.setTargetDate(null);
    bare.setMonthlyNeeded(null);
    bare.setOnTrack(null);
    bare.setIcon(null);
    bare.setColor(null);
    when(savingsService.getSavingsGoals(ENTITY_ID, USER_ID)).thenReturn(bare);

    MockHttpServletResponse response = performGet(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID);

    assertStatus(HttpStatus.OK, response);
    assertJson(
        goalJson(ENTITY_ID)
            .replace("\"target_date\":\"2099-12-31\"", "\"target_date\":null")
            .replace("\"monthly_needed\":1500", "\"monthly_needed\":null")
            .replace("\"on_track\":true", "\"on_track\":null")
            .replace("\"icon\":\"laptop\"", "\"icon\":null")
            .replace("\"color\":\"#1A2B3C\"", "\"color\":null"),
        response);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void getSavingsGoals_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(savingsService.getSavingsGoals(any(UUID.class), eq(USER_ID))).thenThrow(failure);

    assertError(status, message, performGet(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID));
  }

  // ───────── GET /savings ─────────

  @Test
  void listSavingsGoals_ShouldReturn200WithTheGoals() throws Exception {
    SavingsGoalsDto trip = buildGoal();
    trip.setId(OTHER_ENTITY_ID);
    trip.setName("Trip");
    when(savingsService.listSavingsGoals(eq(USER_ID), any(YearMonth.class)))
        .thenReturn(List.of(buildGoal(), trip));

    MockHttpServletResponse response = performGet("/savings?year=2026&month=MARCH");

    assertStatus(HttpStatus.OK, response);
    assertJson(
        "{\"goals\": [%s, %s]}"
            .formatted(goalJson(ENTITY_ID), goalJson(OTHER_ENTITY_ID).replace("Laptop", "Trip")),
        response);
  }

  @Test
  void listSavingsGoals_ShouldReturn200WithAnEmptyListWhenThereAreNoGoals() throws Exception {
    when(savingsService.listSavingsGoals(eq(USER_ID), any(YearMonth.class))).thenReturn(List.of());

    MockHttpServletResponse response = performGet(SAVINGS_ENDPOINT);

    assertStatus(HttpStatus.OK, response);
    assertJson("{\"goals\": []}", response);
  }

  @ParameterizedTest
  @MethodSource("periodQueries")
  void listSavingsGoals_ShouldAskForTheRequestedPeriodOrTheCurrentMonth(
      String query, YearMonth expected) throws Exception {
    when(savingsService.listSavingsGoals(eq(USER_ID), any(YearMonth.class))).thenReturn(List.of());
    YearMonth before = DateUtil.getCurrentYearMonth();

    MockHttpServletResponse response = performGet(SAVINGS_ENDPOINT + query);

    YearMonth after = DateUtil.getCurrentYearMonth();
    assertStatus(HttpStatus.OK, response);
    ArgumentCaptor<YearMonth> period = ArgumentCaptor.forClass(YearMonth.class);
    verify(savingsService).listSavingsGoals(eq(USER_ID), period.capture());
    assertPeriod(period.getValue(), expected, before, after);
  }

  @ParameterizedTest
  @MethodSource("invalidPeriodQueries")
  void listSavingsGoals_ShouldReturn400ForAnInvalidPeriod(String query, String message)
      throws Exception {
    assertError(HttpStatus.BAD_REQUEST, message, performGet(SAVINGS_ENDPOINT + query));

    verifyNoInteractions(savingsService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void listSavingsGoals_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(savingsService.listSavingsGoals(eq(USER_ID), any(YearMonth.class))).thenThrow(failure);

    assertError(status, message, performGet(SAVINGS_ENDPOINT));
  }

  // ───────── DELETE /savings/{id} ─────────

  @Test
  void deleteSavingsGoals_ShouldReturn204WithoutABody() throws Exception {
    MockHttpServletResponse response = performDelete(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID);

    assertStatus(HttpStatus.NO_CONTENT, response);
    assertEmptyBody(response);
    verify(savingsService).deleteSavingsGoals(ENTITY_ID, USER_ID);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void deleteSavingsGoals_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    doThrow(failure).when(savingsService).deleteSavingsGoals(any(UUID.class), eq(USER_ID));

    assertError(status, message, performDelete(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID));
  }

  // ───────── POST /savings/{id}/contributions ─────────

  @Test
  void createContribution_ShouldReturn201WithTheContributionAndTheGoal() throws Exception {
    when(savingsService.createContribution(eq(ENTITY_ID), any(SavingsContributionDto.class)))
        .thenReturn(buildContributionResult());

    MockHttpServletResponse response =
        performPost(
            SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID + SAVINGS_CONTRIBUTION_ENDPOINT,
            validContributionBody());

    assertStatus(HttpStatus.CREATED, response);
    assertJson(contributionResultJson(), response);
  }

  @Test
  void createContribution_ShouldCreateItForTheSignedInUser() throws Exception {
    when(savingsService.createContribution(eq(ENTITY_ID), any(SavingsContributionDto.class)))
        .thenReturn(buildContributionResult());

    performPost(
        SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID + SAVINGS_CONTRIBUTION_ENDPOINT,
        validContributionBody());

    ArgumentCaptor<SavingsContributionDto> captor =
        ArgumentCaptor.forClass(SavingsContributionDto.class);
    verify(savingsService).createContribution(eq(ENTITY_ID), captor.capture());
    assertSame(user, captor.getValue().getUser());
  }

  @ParameterizedTest
  @MethodSource("invalidContributionBodies")
  void createContribution_ShouldReturn400ForEveryInvalidField(
      Map<String, Object> body, List<String> expectedFields) throws Exception {
    assertValidationFields(
        performPost(
            SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID + SAVINGS_CONTRIBUTION_ENDPOINT, body),
        expectedFields);

    verifyNoInteractions(savingsService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void createContribution_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(savingsService.createContribution(any(UUID.class), any(SavingsContributionDto.class)))
        .thenThrow(failure);

    assertError(
        status,
        message,
        performPost(
            SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID + SAVINGS_CONTRIBUTION_ENDPOINT,
            validContributionBody()));
  }

  // ───────── GET /savings/{id}/contributions ─────────

  @Test
  void listContributions_ShouldReturn200WithTheContributions() throws Exception {
    SavingsContributionDto withdrawal = buildContribution();
    withdrawal.setId(OTHER_ENTITY_ID);
    withdrawal.setAmount(-500L);
    withdrawal.setNote(null);
    when(savingsService.listContributions(ENTITY_ID, USER_ID))
        .thenReturn(List.of(buildContribution(), withdrawal));

    MockHttpServletResponse response =
        performGet(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID + SAVINGS_CONTRIBUTION_ENDPOINT);

    assertStatus(HttpStatus.OK, response);
    assertJson(
        "{\"contributions\": [%s, %s]}"
            .formatted(
                contributionJson(),
                contributionJson()
                    .replace(CONTRIBUTION_ID.toString(), OTHER_ENTITY_ID.toString())
                    .replace("\"amount\":2500", "\"amount\":-500")
                    .replace("\"note\":\"birthday money\"", "\"note\":null")),
        response);
  }

  @Test
  void listContributions_ShouldReturn200WithAnEmptyListWhenThereAreNone() throws Exception {
    when(savingsService.listContributions(ENTITY_ID, USER_ID)).thenReturn(List.of());

    MockHttpServletResponse response =
        performGet(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID + SAVINGS_CONTRIBUTION_ENDPOINT);

    assertStatus(HttpStatus.OK, response);
    assertJson("{\"contributions\": []}", response);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void listContributions_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(savingsService.listContributions(any(UUID.class), eq(USER_ID))).thenThrow(failure);

    assertError(
        status,
        message,
        performGet(SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID + SAVINGS_CONTRIBUTION_ENDPOINT));
  }

  // ───────── PUT /savings/{id}/contributions/{contributionId} ─────────

  @Test
  void updateContribution_ShouldReturn200WithTheContributionAndTheGoal() throws Exception {
    when(savingsService.updateContribution(
            eq(ENTITY_ID), eq(CONTRIBUTION_ID), any(SavingsContributionDto.class)))
        .thenReturn(buildContributionResult());

    MockHttpServletResponse response = performPut(contributionUrl(), validContributionBody());

    assertStatus(HttpStatus.OK, response);
    assertJson(contributionResultJson(), response);
  }

  @Test
  void updateContribution_ShouldUpdateItForTheSignedInUser() throws Exception {
    when(savingsService.updateContribution(
            eq(ENTITY_ID), eq(CONTRIBUTION_ID), any(SavingsContributionDto.class)))
        .thenReturn(buildContributionResult());

    performPut(contributionUrl(), validContributionBody());

    ArgumentCaptor<SavingsContributionDto> captor =
        ArgumentCaptor.forClass(SavingsContributionDto.class);
    verify(savingsService).updateContribution(eq(ENTITY_ID), eq(CONTRIBUTION_ID), captor.capture());
    assertSame(user, captor.getValue().getUser());
  }

  @ParameterizedTest
  @MethodSource("invalidContributionBodies")
  void updateContribution_ShouldReturn400ForEveryInvalidField(
      Map<String, Object> body, List<String> expectedFields) throws Exception {
    assertValidationFields(performPut(contributionUrl(), body), expectedFields);

    verifyNoInteractions(savingsService);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void updateContribution_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(savingsService.updateContribution(
            any(UUID.class), any(UUID.class), any(SavingsContributionDto.class)))
        .thenThrow(failure);

    assertError(status, message, performPut(contributionUrl(), validContributionBody()));
  }

  // ───────── DELETE /savings/{id}/contributions/{contributionId} ─────────

  @Test
  void deleteContribution_ShouldReturn200WithTheUpdatedGoal() throws Exception {
    when(savingsService.deleteContribution(ENTITY_ID, CONTRIBUTION_ID, USER_ID))
        .thenReturn(buildGoal());

    MockHttpServletResponse response = performDelete(contributionUrl());

    assertStatus(HttpStatus.OK, response);
    assertJson(goalJson(ENTITY_ID), response);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void deleteContribution_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(savingsService.deleteContribution(any(UUID.class), any(UUID.class), eq(USER_ID)))
        .thenThrow(failure);

    assertError(status, message, performDelete(contributionUrl()));
  }

  // ───────── GET /savings/summary ─────────

  @Test
  void summary_ShouldReturn200WithTheSummary() throws Exception {
    when(savingsService.getSummary(eq(USER_ID), any(YearMonth.class)))
        .thenReturn(new SavingsSummary(45_000, 2, 200_000, 40_000));

    MockHttpServletResponse response =
        performGet(SAVINGS_ENDPOINT + SUMMARY_SUFFIX + "?year=2026&month=3");

    assertStatus(HttpStatus.OK, response);
    assertJson(
        "{\"total_saved\": 45000, \"goal_count\": 2, \"combined_target\": 200000,"
            + " \"added_this_month\": 40000}",
        response);
  }

  @ParameterizedTest
  @MethodSource("summaryQueries")
  void summary_ShouldAskForTheRequestedPeriodOrTheCurrentMonth(String query, YearMonth expected)
      throws Exception {
    when(savingsService.getSummary(eq(USER_ID), any(YearMonth.class)))
        .thenReturn(new SavingsSummary(0, 0, 0, 0));
    YearMonth before = DateUtil.getCurrentYearMonth();

    MockHttpServletResponse response = performGet(SAVINGS_ENDPOINT + SUMMARY_SUFFIX + query);

    YearMonth after = DateUtil.getCurrentYearMonth();
    assertStatus(HttpStatus.OK, response);
    ArgumentCaptor<YearMonth> period = ArgumentCaptor.forClass(YearMonth.class);
    verify(savingsService).getSummary(eq(USER_ID), period.capture());
    assertPeriod(period.getValue(), expected, before, after);
  }

  @ParameterizedTest
  @MethodSource("serviceFailures")
  void summary_ShouldTranslateServiceFailures(
      RuntimeException failure, HttpStatus status, String message) throws Exception {
    when(savingsService.getSummary(eq(USER_ID), any(YearMonth.class))).thenThrow(failure);

    assertError(status, message, performGet(SAVINGS_ENDPOINT + SUMMARY_SUFFIX));
  }

  // ───────── ids that are not UUIDs ─────────

  @ParameterizedTest
  @MethodSource("urlsWithABadId")
  void everyEndpointWithAnIdReturns400WhenTheIdIsNotAUuid(
      HttpMethod method, String url, String badValue) throws Exception {
    MockHttpServletResponse response = performRequest(method, url, validGoalBody());

    assertError(HttpStatus.BAD_REQUEST, "Invalid path value: '" + badValue + "'", response);
    verifyNoInteractions(savingsService);
  }

  // ───────── helpers ─────────

  private static String contributionUrl() {
    return SAVINGS_ENDPOINT_WITH_ID_DETAIL
        + ENTITY_ID
        + SAVINGS_CONTRIBUTION_ENDPOINT_WITH_ID_DETAIL
        + CONTRIBUTION_ID;
  }

  private SavingsGoalsDto buildGoal() {
    SavingsGoalsDto goal = new SavingsGoalsDto();
    goal.setId(ENTITY_ID);
    goal.setUser(user);
    goal.setName("Laptop");
    goal.setTargetAmount(10_000);
    goal.setCurrentAmount(2_500);
    goal.setRemainingAmount(7_500);
    goal.setPercentComplete(25.0);
    goal.setTargetDate(TARGET_DATE);
    goal.setMonthlyNeeded(1_500L);
    goal.setAddedThisMonth(500);
    goal.setOnTrack(true);
    goal.setStatus(ACTIVE);
    goal.setIcon("laptop");
    goal.setColor("#1A2B3C");
    goal.setCreatedAt(CREATED_AT);
    goal.setUpdatedAt(UPDATED_AT);
    return goal;
  }

  private SavingsContributionDto buildContribution() {
    SavingsContributionDto contribution = new SavingsContributionDto();
    contribution.setId(CONTRIBUTION_ID);
    contribution.setUser(user);
    contribution.setGoalId(ENTITY_ID);
    contribution.setAmount(2_500L);
    contribution.setContributedAt(LocalDate.of(2026, 3, 5));
    contribution.setContributedBy("alice@example.com");
    contribution.setNote("birthday money");
    contribution.setCreatedAt(CREATED_AT);
    return contribution;
  }

  private ContributionResult buildContributionResult() {
    return new ContributionResult(buildContribution(), buildGoal());
  }

  private static String goalJson(UUID id) {
    return """
    {"id":"%s","name":"Laptop","target_amount":10000,"current_amount":2500,
     "remaining_amount":7500,"percent_complete":25.0,"target_date":"2099-12-31",
     "monthly_needed":1500,"added_this_month":500,"on_track":true,"status":"ACTIVE",
     "icon":"laptop","color":"#1A2B3C","created_at":"2026-03-01T08:00:00Z",
     "updated_at":"2026-03-02T09:30:00Z"}
    """
        .formatted(id)
        .replace("\n", "");
  }

  private static String contributionJson() {
    return """
    {"id":"%s","goal_id":"%s","amount":2500,"contributed_at":"2026-03-05",
     "contributed_by":"alice@example.com","note":"birthday money",
     "created_at":"2026-03-01T08:00:00Z"}
    """
        .formatted(CONTRIBUTION_ID, ENTITY_ID)
        .replace("\n", "");
  }

  private static String contributionResultJson() {
    return "{\"contribution\": %s, \"goal\": %s}"
        .formatted(contributionJson(), goalJson(ENTITY_ID));
  }

  private static Map<String, Object> validContributionBody() {
    return Map.of("amount", 2_500, "note", "Payday");
  }

  private static Stream<Arguments> invalidContributionBodies() {
    return Stream.of(
        Arguments.of(Map.of(), List.of("amount")),
        Arguments.of(Map.of("amount", 0), List.of("amount")),
        Arguments.of(Map.of("amount", -1), List.of("amount")),
        Arguments.of(Map.of("amount", 1, "note", "n".repeat(256)), List.of("note")));
  }

  private static Map<String, Object> validGoalBody() {
    return Map.of(
        "name", "Laptop",
        "target_amount", 10_000,
        "target_date", "2099-12-31",
        "icon", "laptop",
        "color", "#1A2B3C");
  }

  // a past date on edit is checked by the service, not by the request validation
  private static Stream<Arguments> invalidGoalEditBodies() {
    return invalidGoalBodies()
        .filter(a -> !"2000-01-01".equals(((Map<?, ?>) a.get()[0]).get("target_date")));
  }

  private static Stream<Arguments> invalidGoalBodies() {
    Map<String, Object> valid = validGoalBody();
    return Stream.of(
        Arguments.of(Map.of(), List.of("name", "target_amount")),
        Arguments.of(without(valid, "name"), List.of("name")),
        Arguments.of(with(valid, "name", ""), List.of("name")),
        Arguments.of(with(valid, "name", "   "), List.of("name")),
        Arguments.of(with(valid, "name", "n".repeat(101)), List.of("name")),
        Arguments.of(without(valid, "target_amount"), List.of("target_amount")),
        Arguments.of(with(valid, "target_amount", null), List.of("target_amount")),
        Arguments.of(with(valid, "target_amount", 0), List.of("target_amount")),
        Arguments.of(with(valid, "target_amount", -1), List.of("target_amount")),
        Arguments.of(with(valid, "target_date", "2000-01-01"), List.of("target_date")),
        Arguments.of(with(valid, "icon", "i".repeat(51)), List.of("icon")),
        Arguments.of(with(valid, "color", "red"), List.of("color")),
        Arguments.of(with(valid, "color", "#12345"), List.of("color")),
        Arguments.of(with(valid, "color", "1A2B3C"), List.of("color")),
        Arguments.of(with(valid, "color", "#GGGGGG"), List.of("color")),
        Arguments.of(
            with(valid, "name", "", "target_amount", 0), List.of("name", "target_amount")));
  }

  private static Stream<Arguments> summaryQueries() {
    return Stream.of(
        Arguments.of("?year=2026&month=3", YearMonth.of(2026, 3)),
        Arguments.of("?year=2026&month=12", YearMonth.of(2026, 12)),
        Arguments.of("?year=2026", null),
        Arguments.of("?month=3", null),
        Arguments.of("", null));
  }

  private static Stream<Arguments> urlsWithABadId() {
    return Stream.of(
        Arguments.of(HttpMethod.GET, "/savings/not-a-uuid", "not-a-uuid"),
        Arguments.of(HttpMethod.PUT, "/savings/not-a-uuid", "not-a-uuid"),
        Arguments.of(HttpMethod.DELETE, "/savings/not-a-uuid", "not-a-uuid"),
        Arguments.of(HttpMethod.POST, "/savings/123/contributions", "123"),
        Arguments.of(HttpMethod.GET, "/savings/123/contributions", "123"),
        Arguments.of(
            HttpMethod.PUT,
            SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID + "/contributions/nope",
            "nope"),
        Arguments.of(
            HttpMethod.DELETE,
            SAVINGS_ENDPOINT_WITH_ID_DETAIL + ENTITY_ID + "/contributions/nope",
            "nope"),
        Arguments.of(HttpMethod.PUT, "/savings/nope/contributions/" + CONTRIBUTION_ID, "nope"));
  }
}
