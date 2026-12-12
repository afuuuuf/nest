package nest.com.budget_app.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import nest.com.budget_app.mappers.TransactionMapper;
import nest.com.budget_app.repositories.TransactionRepository;
import nest.com.budget_app.services.impl.TransactionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TransactionServiceImplTest {

  private TransactionServiceImpl transactionService;

  @BeforeEach
  void setUp() {
    transactionService =
        new TransactionServiceImpl(
            mock(TransactionMapper.class), mock(TransactionRepository.class));
  }

  @Test
  void calculatesNetCashFlow() {
    assertThat(transactionService.getNetCashFlow(10_000L, 3_500L)).isEqualTo(6_500L);
  }

  @Test
  void calculatesNetSavingsRateAsPercentageOfIncome() {
    assertThat(transactionService.getNetSavingsRate(10_000L, 3_500L)).isEqualTo(65.0);
  }

  @Test
  void returnsZeroSavingsRateWhenThereIsNoIncome() {
    assertThat(transactionService.getNetSavingsRate(0L, 3_500L)).isZero();
  }
}
