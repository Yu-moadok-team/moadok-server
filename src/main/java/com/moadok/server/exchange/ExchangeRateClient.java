package com.moadok.server.exchange;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Frankfurter(유럽중앙은행 기준 환율) 조회. API 키가 필요 없고, 주말·공휴일은 직전 영업일 환율을 돌려줍니다.
 * 예: GET https://api.frankfurter.dev/v1/2026-06-09?base=USD&symbols=KRW
 *     → {"base":"USD","date":"2026-06-09","rates":{"KRW":1525.48}}
 */
@Slf4j
@Component
public class ExchangeRateClient {
    private final ObjectMapper json;
    private final String baseUrl;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public ExchangeRateClient(ObjectMapper json,
                              @Value("${moadok.exchange.base-url:https://api.frankfurter.dev/v1}") String baseUrl) {
        this.json = json;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public record Quote(LocalDate publishedDate, BigDecimal krwPerUnit) {}

    /** date 가 null 이면 최신 환율. 지원하지 않는 통화·네트워크 오류면 empty */
    public Optional<Quote> fetch(String currency, LocalDate date) {
        if (!currency.matches("[A-Z]{3}")) {
            return Optional.empty();
        }
        URI uri = URI.create(baseUrl + "/" + (date == null ? "latest" : date.toString())
                + "?base=" + currency + "&symbols=KRW");
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(4))
                .header("User-Agent", "Moadok/1.0 (exchange rate lookup)")
                .GET().build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("환율 조회 실패 currency={} date={} status={}", currency, date, response.statusCode());
                return Optional.empty();
            }
            return parse(json.readTree(response.body()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (java.io.IOException | RuntimeException e) { // JacksonException 포함
            log.warn("환율 조회 실패 currency={} date={}", currency, date, e);
            return Optional.empty();
        }
    }

    static Optional<Quote> parse(JsonNode root) {
        JsonNode rate = root.path("rates").path("KRW");
        String date = root.path("date").asString();
        if (!rate.isNumber() || date.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal value = rate.decimalValue();
        if (value.signum() <= 0) {
            return Optional.empty();
        }
        return Optional.of(new Quote(LocalDate.parse(date), value));
    }
}
