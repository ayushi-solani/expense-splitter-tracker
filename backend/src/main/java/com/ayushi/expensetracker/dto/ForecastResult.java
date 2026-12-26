package com.ayushi.expensetracker.dto;

import java.math.BigDecimal;
import java.util.List;

public record ForecastResult(
        String currency,
        String category,                  // null means all categories
        String targetMonth,
        BigDecimal predictedAmount,
        BigDecimal rangeLow,              // null when there is too little history for a range
        BigDecimal rangeHigh,
        BigDecimal trendPerMonth,         // null unless a trend line was fitted
        String method,                    // none | average | linear-regression
        int monthsUsed,
        BigDecimal currentMonthSoFar,     // spent so far in the current (incomplete) month
        String note,
        List<TrendResponse.MonthlyTotal> history,   // the complete months the forecast learned from
        List<String> skippedCurrencies) {
}