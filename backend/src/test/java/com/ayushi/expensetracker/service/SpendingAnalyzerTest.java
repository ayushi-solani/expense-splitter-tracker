package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.TrackerSummary;
import com.ayushi.expensetracker.dto.TrendResponse.MonthlyTotal;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpendingAnalyzerTest {

    private static SpendingAnalyzer.Entry e(String date, String category, String amount) {
        return new SpendingAnalyzer.Entry(LocalDate.parse(date), category, new BigDecimal(amount));
    }

    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
    }

    @Test
    void monthSoFarIsComparedWithTheSameDaysLastMonth() {
        // 12 Nov 2026 is a Thursday, so the week runs from Monday 9 Nov
        List<SpendingAnalyzer.Entry> entries = List.of(
                e("2026-10-05", "FOOD", "1000"),
                e("2026-10-10", "TRANSPORT", "500"),
                e("2026-10-20", "FOOD", "4000"),     // after 12 Oct: must not count as "same days"
                e("2026-11-03", "FOOD", "2000"),
                e("2026-11-09", "food", "500"),      // lower case: same category as FOOD
                e("2026-11-10", "TRANSPORT", "1000"));

        TrackerSummary s = SpendingAnalyzer.summarize(
                entries, YearMonth.of(2026, 11), LocalDate.of(2026, 11, 12), "INR", List.of());

        assertTrue(s.monthToDate());
        assertEquals(LocalDate.of(2026, 10, 12), s.previousPeriodEnd());
        assertMoney("3500", s.total());
        assertMoney("1500", s.previousTotal());
        assertMoney("133.3", s.changePercent());

        assertEquals("FOOD", s.categories().get(0).category());
        assertMoney("2500", s.categories().get(0).amount());
        assertMoney("71.4", s.categories().get(0).percentOfTotal());
        assertMoney("150.0", s.categories().get(0).changePercent());
        assertEquals("TRANSPORT", s.categories().get(1).category());
        assertMoney("28.6", s.categories().get(1).percentOfTotal());

        // Week so far (9 to 12 Nov) against 2 to 5 Nov
        assertMoney("1500", s.week().total());
        assertMoney("2000", s.week().previousTotal());
        assertMoney("-25.0", s.week().changePercent());

        assertTrue(s.insights().stream().anyMatch(i -> i.contains("so far this month")));
        assertTrue(s.insights().stream().anyMatch(i -> i.contains("Food is your biggest category")));
    }

    @Test
    void pastMonthIsComparedWithTheFullMonthBefore() {
        List<SpendingAnalyzer.Entry> entries = List.of(
                e("2026-10-31", "FOOD", "100"),      // last day of October must count
                e("2026-11-15", "FOOD", "300"));

        TrackerSummary s = SpendingAnalyzer.summarize(
                entries, YearMonth.of(2026, 11), LocalDate.of(2026, 12, 5), "INR", List.of());

        assertFalse(s.monthToDate());
        assertEquals(LocalDate.of(2026, 11, 30), s.periodEnd());
        assertEquals(LocalDate.of(2026, 10, 31), s.previousPeriodEnd());
        assertMoney("300", s.total());
        assertMoney("100", s.previousTotal());
        assertMoney("200.0", s.changePercent());
        assertTrue(s.insights().stream().anyMatch(i -> i.contains("in 2026-11")));
    }

    @Test
    void flagsAWeekThatIsMuchHigherThanUsual() {
        // Usual weekly food spend = 400 over the previous 4 weeks / 4 = 100. This week: 500.
        List<SpendingAnalyzer.Entry> entries = List.of(
                e("2026-10-20", "FOOD", "400"),
                e("2026-11-10", "FOOD", "500"));

        TrackerSummary s = SpendingAnalyzer.summarize(
                entries, YearMonth.of(2026, 11), LocalDate.of(2026, 11, 12), "INR", List.of());

        assertTrue(s.insights().stream()
                .anyMatch(i -> i.contains("5.0x your usual weekly amount on Food")));
    }

    @Test
    void rejectsAFutureMonth() {
        assertThrows(IllegalArgumentException.class, () -> SpendingAnalyzer.summarize(
                List.of(), YearMonth.of(2027, 1), LocalDate.of(2026, 11, 12), "INR", List.of()));
    }

    @Test
    void reportsSkippedCurrencies() {
        TrackerSummary s = SpendingAnalyzer.summarize(
                List.of(e("2026-11-03", "FOOD", "100")),
                YearMonth.of(2026, 11), LocalDate.of(2026, 11, 12), "INR", List.of("USD"));

        assertEquals(List.of("USD"), s.skippedCurrencies());
        assertTrue(s.insights().stream().anyMatch(i -> i.contains("USD")));
    }

    @Test
    void monthlyTotalsFillMissingMonthsWithZeroAndMarkTheCurrentMonthIncomplete() {
        List<SpendingAnalyzer.Entry> entries = List.of(
                e("2026-09-04", "FOOD", "1000"),
                e("2026-11-02", "FOOD", "500"),
                e("2026-11-03", "TRANSPORT", "300"));

        List<MonthlyTotal> all = SpendingAnalyzer.monthlyTotals(
                entries, null, YearMonth.of(2026, 11), 3, LocalDate.of(2026, 11, 12));

        assertEquals(3, all.size());
        assertEquals("2026-09", all.get(0).month());
        assertMoney("1000", all.get(0).amount());
        assertTrue(all.get(0).complete());
        assertMoney("0", all.get(1).amount());
        assertMoney("800", all.get(2).amount());
        assertFalse(all.get(2).complete());

        List<MonthlyTotal> foodOnly = SpendingAnalyzer.monthlyTotals(
                entries, "food", YearMonth.of(2026, 11), 3, LocalDate.of(2026, 11, 12));
        assertMoney("500", foodOnly.get(2).amount());
    }
}