package com.moadok.server.exchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

class ExchangeRateServiceTest {
    private final ExchangeRateRepository repository = mock(ExchangeRateRepository.class);
    private final ExchangeRateClient client = mock(ExchangeRateClient.class);
    private final ExchangeRateService service =
            new ExchangeRateService(repository, client, mock(PlatformTransactionManager.class));

    private static final LocalDate PAST = LocalDate.of(2026, 6, 9);

    @Test
    void krwIsNotConverted() {
        assertEquals(Optional.of(17_000L), service.toKrw(17_000, "KRW", PAST));
        assertEquals(Optional.of(17_000L), service.toKrw(17_000, null, PAST));
        verify(client, never()).fetch(anyString(), any());
    }

    @Test
    void pastDateUsesThatDaysRateAndCachesIt() {
        when(repository.findByCurrencyAndRateDate("USD", PAST)).thenReturn(Optional.empty());
        when(client.fetch("USD", PAST)).thenReturn(Optional.of(
                new ExchangeRateClient.Quote(PAST, new BigDecimal("1525.48"))));

        // $22 × 1525.48 = 33,560.56 → 33,561원 (반올림)
        assertEquals(Optional.of(33_561L), service.toKrw(22, "usd", PAST));
        verify(repository).save(any(ExchangeRate.class));
    }

    @Test
    void cachedPastRateSkipsApi() {
        when(repository.findByCurrencyAndRateDate("USD", PAST)).thenReturn(Optional.of(
                new ExchangeRate("USD", PAST, PAST, new BigDecimal("1500"))));

        assertEquals(Optional.of(30_000L), service.toKrw(20, "USD", PAST));
        verify(client, never()).fetch(anyString(), any());
    }

    @Test
    void futureDateUsesLatestRateOncePerHour() {
        LocalDate future = ExchangeRateService.today().plusDays(10);
        when(client.fetch("USD", null)).thenReturn(Optional.of(
                new ExchangeRateClient.Quote(ExchangeRateService.today(), new BigDecimal("1400"))));

        assertEquals(Optional.of(28_000L), service.toKrw(20, "USD", future));
        assertEquals(Optional.of(28_000L), service.toKrw(20, "USD", future.plusDays(1)));
        verify(client, times(1)).fetch("USD", null);
    }

    @Test
    void apiFailureFallsBackToLastStoredRate() {
        when(repository.findByCurrencyAndRateDate("USD", PAST)).thenReturn(Optional.empty());
        when(client.fetch("USD", PAST)).thenReturn(Optional.empty());
        when(repository.findFirstByCurrencyOrderByRateDateDesc("USD")).thenReturn(Optional.of(
                new ExchangeRate("USD", PAST.minusDays(3), PAST.minusDays(3), new BigDecimal("1510"))));

        assertEquals(Optional.of(30_200L), service.toKrw(20, "USD", PAST));
    }

    @Test
    void noRateAtAllIsEmpty() {
        when(repository.findByCurrencyAndRateDate("JPY", PAST)).thenReturn(Optional.empty());
        when(client.fetch("JPY", PAST)).thenReturn(Optional.empty());
        when(repository.findFirstByCurrencyOrderByRateDateDesc("JPY")).thenReturn(Optional.empty());

        assertTrue(service.toKrw(1000, "JPY", PAST).isEmpty());
    }

    @Test
    void parsesFrankfurterResponse() {
        var root = new ObjectMapper().readTree(
                "{\"amount\":1.0,\"base\":\"USD\",\"date\":\"2026-06-12\",\"rates\":{\"KRW\":1520.21}}");
        var quote = ExchangeRateClient.parse(root).orElseThrow();
        assertEquals(LocalDate.of(2026, 6, 12), quote.publishedDate());
        assertEquals(new BigDecimal("1520.21"), quote.krwPerUnit());
        assertTrue(ExchangeRateClient.parse(new ObjectMapper().readTree("{\"message\":\"not found\"}")).isEmpty());
    }
}
