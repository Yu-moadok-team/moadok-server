package com.moadok.server.exchange;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, Long> {
    Optional<ExchangeRate> findByCurrencyAndRateDate(String currency, LocalDate rateDate);

    /** 환율 API 장애 시 대체값: 가장 최근에 저장된 환율 */
    Optional<ExchangeRate> findFirstByCurrencyOrderByRateDateDesc(String currency);
}
