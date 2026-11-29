package com.moadok.server.exchange;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 지난 날짜의 환율 캐시 (1 단위 외화 = krwPerUnit 원).
 * rateDate 는 "조회한 결제일"이고, 주말·공휴일이면 실제 환율은 직전 영업일 값입니다(publishedDate).
 * 지난 날짜의 환율은 바뀌지 않으므로 한 번 저장하면 다시 조회하지 않습니다.
 */
@Entity
@Table(name = "exchange_rates", uniqueConstraints =
        @UniqueConstraint(columnNames = {"currency", "rate_date"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ExchangeRate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "rate_date", nullable = false)
    private LocalDate rateDate;

    @Column(name = "published_date", nullable = false)
    private LocalDate publishedDate;

    @Column(name = "krw_per_unit", nullable = false, precision = 19, scale = 6)
    private BigDecimal krwPerUnit;

    public ExchangeRate(String currency, LocalDate rateDate, LocalDate publishedDate, BigDecimal krwPerUnit) {
        this.currency = currency;
        this.rateDate = rateDate;
        this.publishedDate = publishedDate;
        this.krwPerUnit = krwPerUnit;
    }
}
