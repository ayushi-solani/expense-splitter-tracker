package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.TrendResponse.MonthlyTotal;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ForecastHistoryTest {

    private static MonthlyTotal m(String month, String amount, boolean complete) {
        return new MonthlyTotal(month, new BigDecimal(amount), complete);
    }

    private static List<String> labels(List<MonthlyTotal> months) {
        return months.stream().map(MonthlyTotal::month).toList();
    }

    @Test
    void dropsTheIncompleteCurrentMonth() {
        List<MonthlyTotal> input = List.of(
                m("2026-10", "100", true), m("2026-11", "200", true), m("2026-12", "50", false));

        assertEquals(List.of("2026-10", "2026-11"), labels(ForecastHistory.prepare(input)));
    }

    @Test
    void dropsLeadingZerosButKeepsZerosInTheMiddle() {
        List<MonthlyTotal> input = List.of(
                m("2026-07", "0", true), m("2026-08", "0", true), m("2026-09", "100", true),
                m("2026-10", "0", true), m("2026-11", "200", true));

        assertEquals(List.of("2026-09", "2026-10", "2026-11"), labels(ForecastHistory.prepare(input)));
    }

    @Test
    void allZeroMonthsGiveAnEmptyHistory() {
        List<MonthlyTotal> input = List.of(m("2026-10", "0", true), m("2026-11", "0", true));

        assertEquals(0, ForecastHistory.prepare(input).size());
    }

    @Test
    void emptyInputGivesEmptyHistory() {
        assertEquals(0, ForecastHistory.prepare(List.of()).size());
    }
}