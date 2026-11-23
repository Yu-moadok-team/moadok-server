package com.moadok.server.subscription.controller;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import com.moadok.server.subscription.dto.MonthlyStatisticsResponse;
import com.moadok.server.subscription.service.MonthlyStatisticsService;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MonthlyStatisticsController {
    private final MonthlyStatisticsService statistics;

    @GetMapping("/api/statistics/monthly")
    public MonthlyStatisticsResponse monthly(@RequestParam(defaultValue = "") String yearMonth) {
        if (!yearMonth.matches("[0-9]{4}-[0-9]{2}")) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        try {
            return statistics.calculate(YearMonth.parse(yearMonth));
        } catch (DateTimeParseException e) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }
}
