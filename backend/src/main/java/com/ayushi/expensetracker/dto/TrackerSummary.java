package com.ayushi.expensetracker.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record TrackerSummary(
        String currency,
        String month,
        boolean monthToDate,
        LocalDate periodStart,
        LocalDate periodEnd,
        LocalDate previousPeriodStart,
        LocalDate previousPeriodEnd,
        BigDecimal total,
        BigDecimal previousTotal,
        BigDecimal changePercent,          // null when there is nothing to compare with
        List<CategoryBreakdown> categories,
        WeekSummary week,
        List<String> insights,
        List<String> skippedCurrencies) {

    public record CategoryBreakdown(
            String category,
            BigDecimal amount,
            BigDecimal percentOfTotal,
            BigDecimal previousAmount,
            BigDecimal changePercent) {     // null when previousAmount is zero
    }

    public record WeekSummary(
            LocalDate start,
            LocalDate end,
            LocalDate previousStart,
            LocalDate previousEnd,
            BigDecimal total,
            BigDecimal previousTotal,
            BigDecimal changePercent,
            List<CategoryBreakdown> categories) {
    }
}