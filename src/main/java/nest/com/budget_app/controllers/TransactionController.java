package nest.com.budget_app.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.time.Month;
import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import nest.com.budget_app.controllers.dtos.requests.TransactionUpsertRequest;
import nest.com.budget_app.controllers.dtos.responses.PageResponse;
import nest.com.budget_app.controllers.dtos.responses.TransactionUpsertResponse;
import nest.com.budget_app.dtos.TransactionDto;
import nest.com.budget_app.dtos.TransactionFilter;
import nest.com.budget_app.entities.User;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.enums.TransactionFlow;
import nest.com.budget_app.mappers.TransactionMapper;
import nest.com.budget_app.services.TransactionService;
import nest.com.budget_app.utils.DateUtil;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/transactions")
@RequiredArgsConstructor
@Validated
public class TransactionController {

  private final TransactionService transactionService;
  private final TransactionMapper transactionMapper;

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public TransactionUpsertResponse createTransaction(
      @AuthenticationPrincipal User user, @Valid @RequestBody TransactionUpsertRequest request) {
    return Optional.of(request)
        .map(r -> transactionMapper.toDto(r, user))
        .map(transactionService::createTransaction)
        .map(transactionMapper::toResp)
        .orElseThrow();
  }

  @GetMapping("/{id}")
  public TransactionUpsertResponse getTransactionDetails(
      @AuthenticationPrincipal User user, @PathVariable String id) {
    TransactionDto transactionDto =
        transactionService.getTransactionDetails(UUID.fromString(id), user);
    return transactionMapper.toResp(transactionDto);
  }

  @GetMapping
  public PageResponse<TransactionUpsertResponse> getTransactions(
      @AuthenticationPrincipal User user,
      @RequestParam(required = false) TransactionFlow flow,
      @RequestParam(required = false) Category category,
      @RequestParam(required = false) @Min(2000) @Max(2100) Integer year,
      @RequestParam(required = false) Month month,
      @RequestParam(required = false) String q,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    Instant from = null, to = null;
    if (year != null && month != null) {
      YearMonth ym = YearMonth.of(year, month);
      from = DateUtil.startOfMonth(ym);
      to = DateUtil.endOfMonth(ym);
    }
    Page<TransactionDto> result =
        transactionService.getTransactions(
            user.getId(), new TransactionFilter(flow, category, from, to, q), page, size);
    return new PageResponse<>(
        transactionMapper.toResps(result.getContent()), result.getTotalElements(), page, size);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteTransaction(@AuthenticationPrincipal User user, @PathVariable String id) {
    transactionService.deleteTransaction(UUID.fromString(id), user);
  }
}
