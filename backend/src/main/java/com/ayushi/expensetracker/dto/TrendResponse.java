package com.ayushi.expensetracker.dto;

import java.math.BigDecimal;
import java.util.List;

public record TrendResponse(
        String currency,
        String category,                   // null means all categories
        List<MonthlyTotal> months,
        List<String> skippedCurrencies) {

    // complete = the month is fully in the past. The forecast should only learn from complete months.
    public record MonthlyTotal(String month, BigDecimal amount, boolean complete) {
    }
}