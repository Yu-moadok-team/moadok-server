package com.moadok.server.exchange;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 외화 금액을 "결제 당일 환율"로 원화 환산합니다.
 * <ul>
 *   <li>지난 결제일: 그날 환율(주말·공휴일은 직전 영업일). DB에 캐시하고 다시 조회하지 않음</li>
 *   <li>오늘·앞으로의 결제일: 아직 그날 환율이 없으므로 최신 환율 (메모리 캐시 1시간)</li>
 *   <li>환율 API 장애: 마지막으로 저장된 환율로 대체. 그것도 없으면 환산 불가(empty)</li>
 * </ul>
 * 실제 카드 청구액(카드사 환율·해외결제 수수료)과는 차이가 있는 참고용 금액입니다.
 */
@Slf4j
@Service
public class ExchangeRateService {
    public static final String KRW = "KRW";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration LATEST_TTL = Duration.ofHours(1);

    private final ExchangeRateRepository repository;
    private final ExchangeRateClient client;
    private final TransactionTemplate newTransaction;
    private final Map<String, Latest> latest = new ConcurrentHashMap<>();

    private record Latest(BigDecimal krwPerUnit, Instant fetchedAt) {}

    public ExchangeRateService(ExchangeRateRepository repository, ExchangeRateClient client,
                               PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.client = client;
        // 통계(readOnly 트랜잭션) 안에서 호출돼도 캐시는 별도 트랜잭션으로 저장
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** amount(외화 기본 단위, 예: $22 → 22)를 원화로. 환율을 구할 수 없으면 empty */
    public Optional<Long> toKrw(long amount, String currency, LocalDate paymentDate) {
        return krwPerUnit(currency, paymentDate)
                .map(rate -> rate.multiply(BigDecimal.valueOf(amount))
                        .setScale(0, RoundingMode.HALF_UP).longValueExact());
    }

    public Optional<BigDecimal> krwPerUnit(String currency, LocalDate paymentDate) {
        String code = currency == null ? KRW : currency.strip().toUpperCase();
        if (KRW.equals(code)) {
            return Optional.of(BigDecimal.ONE);
        }
        if (!paymentDate.isBefore(today())) {
            return latest(code);
        }
        Optional<ExchangeRate> cached = repository.findByCurrencyAndRateDate(code, paymentDate);
        if (cached.isPresent()) {
            return Optional.of(cached.get().getKrwPerUnit());
        }
        Optional<ExchangeRateClient.Quote> quote = client.fetch(code, paymentDate);
        if (quote.isPresent()) {
            save(code, paymentDate, quote.get());
            return Optional.of(quote.get().krwPerUnit());
        }
        return fallback(code);
    }

    private Optional<BigDecimal> latest(String code) {
        Latest hit = latest.get(code);
        if (hit != null && hit.fetchedAt().plus(LATEST_TTL).isAfter(Instant.now())) {
            return Optional.of(hit.krwPerUnit());
        }
        Optional<ExchangeRateClient.Quote> quote = client.fetch(code, null);
        if (quote.isPresent()) {
            latest.put(code, new Latest(quote.get().krwPerUnit(), Instant.now()));
            return Optional.of(quote.get().krwPerUnit());
        }
        // 오래된 최신 환율이라도 있으면 사용
        return hit != null ? Optional.of(hit.krwPerUnit()) : fallback(code);
    }

    private Optional<BigDecimal> fallback(String code) {
        Optional<BigDecimal> stored = repository.findFirstByCurrencyOrderByRateDateDesc(code)
                .map(ExchangeRate::getKrwPerUnit);
        if (stored.isEmpty()) {
            log.warn("환율을 구할 수 없어 원화 환산에서 제외합니다. currency={}", code);
        }
        return stored;
    }

    private void save(String code, LocalDate date, ExchangeRateClient.Quote quote) {
        try {
            newTransaction.executeWithoutResult(status -> repository.save(
                    new ExchangeRate(code, date, quote.publishedDate(), quote.krwPerUnit())));
        } catch (DataIntegrityViolationException ignored) {
            // 동시에 같은 날짜를 저장한 경우: 이미 저장된 값과 같으므로 무시
        }
    }

    static LocalDate today() {
        return LocalDate.now(SEOUL);
    }
}
