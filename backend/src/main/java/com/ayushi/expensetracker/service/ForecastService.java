package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.ForecastResult;
import com.ayushi.expensetracker.dto.TrendResponse;
import com.ayushi.expensetracker.dto.TrendResponse.MonthlyTotal;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

@Service
public class ForecastService {

    private final TrackerService trackerService;
    private final ForecastClientService forecastClientService;

    public ForecastService(TrackerService trackerService, ForecastClientService forecastClientService) {
        this.trackerService = trackerService;
        this.forecastClientService = forecastClientService;
    }

    /**
     * @param category null for all spending, otherwise one category
     * @param target   "next" (default) or "current" month
     * @param asOf     optional fixed date, handy for repeatable tests
     */
    public ForecastResult getForecast(String email, String category, int months, String target,
                                      LocalDate asOf, String currency) {
        String when = (target == null || target.isBlank()) ? "next" : target.trim().toLowerCase(Locale.ROOT);
        if (!when.equals("next") && !when.equals("current")) {
            throw new IllegalArgumentException("target must be 'next' or 'current'");
        }

        LocalDate today = asOf != null ? asOf : LocalDate.now();

        // Validates months and currency, and uses the same numbers as the tracker
        TrendResponse trend = trackerService.getTrend(email, months, category, today, currency);

        BigDecimal soFar = trend.months().stream()
                .filter(m -> !m.complete())
                .map(MonthlyTotal::amount)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        List<MonthlyTotal> history = ForecastHistory.prepare(trend.months());

        YearMonth current = YearMonth.from(today);
        YearMonth targetMonth = when.equals("current") ? current : current.plusMonths(1);

        ForecastClientService.ForecastResponse response =
                forecastClientService.forecast(history, targetMonth.toString());

        return new ForecastResult(
                trend.currency(),
                trend.category(),
                targetMonth.toString(),
                money(response.predictedAmount()),
                money(response.rangeLow()),
                money(response.rangeHigh()),
                money(response.trendPerMonth()),
                response.method(),
                response.monthsUsed(),
                soFar,
                response.confidenceNote(),
                history,
                trend.skippedCurrencies());
    }

    private static BigDecimal money(Double value) {
        return value == null ? null : BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}