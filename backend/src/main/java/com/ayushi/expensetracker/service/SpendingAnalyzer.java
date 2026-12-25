package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.TrackerSummary;
import com.ayushi.expensetracker.dto.TrackerSummary.CategoryBreakdown;
import com.ayushi.expensetracker.dto.TrackerSummary.WeekSummary;
import com.ayushi.expensetracker.dto.TrendResponse.MonthlyTotal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Turns a list of spending entries into totals, comparisons and plain-language insights.
 * Everything here is rule-based: percentages, same-period comparisons and simple thresholds.
 */
public final class SpendingAnalyzer {

    public record Entry(LocalDate date, String category, BigDecimal amount) {}

    public record Range(LocalDate start, LocalDate end) {}

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal CATEGORY_CHANGE_PERCENT = BigDecimal.valueOf(20);
    private static final BigDecimal WEEK_CHANGE_PERCENT = BigDecimal.valueOf(50);
    private static final BigDecimal MIN_DIFF_SHARE = new BigDecimal("0.05");
    private static final BigDecimal ANOMALY_RATIO = BigDecimal.valueOf(2);
    private static final BigDecimal ANOMALY_MIN_SHARE = new BigDecimal("0.10");
    private static final int TRAILING_WEEKS = 4;
    private static final int MAX_CATEGORY_INSIGHTS = 3;
    private static final int MAX_WEEK_INSIGHTS = 2;

    private SpendingAnalyzer() {}

    /** The date range of entries needed to build a summary. */
    public static Range neededRange(YearMonth month, LocalDate asOf) {
        LocalDate weekStart = weekStart(asOf);
        LocalDate start = earlier(month.minusMonths(1).atDay(1), weekStart.minusWeeks(TRAILING_WEEKS));
        LocalDate end = later(month.atEndOfMonth(), weekStart.plusDays(6));
        return new Range(start, end);
    }

    public static TrackerSummary summarize(List<Entry> entries, YearMonth month, LocalDate asOf,
                                           String currency, List<String> skippedCurrencies) {
        YearMonth asOfMonth = YearMonth.from(asOf);
        if (month.isAfter(asOfMonth)) {
            throw new IllegalArgumentException("That month is in the future");
        }
        boolean monthToDate = month.equals(asOfMonth);

        // Month so far is compared with the same days last month, a past month with the full one
        LocalDate curStart = month.atDay(1);
        LocalDate curEnd = monthToDate ? asOf : month.atEndOfMonth();
        YearMonth prevMonth = month.minusMonths(1);
        LocalDate prevStart = prevMonth.atDay(1);
        LocalDate prevEnd = monthToDate
                ? earlier(prevMonth.atEndOfMonth(), prevStart.plusDays(curEnd.getDayOfMonth() - 1L))
                : prevMonth.atEndOfMonth();

        Map<String, BigDecimal> cur = totalsByCategory(entries, curStart, curEnd);
        Map<String, BigDecimal> prev = totalsByCategory(entries, prevStart, prevEnd);
        BigDecimal curTotal = sum(cur);
        BigDecimal prevTotal = sum(prev);
        List<CategoryBreakdown> categories = breakdown(cur, prev, curTotal);

        // The week so far (Monday to asOf) against the same days of the week before
        LocalDate weekStart = weekStart(asOf);
        LocalDate prevWeekStart = weekStart.minusWeeks(1);
        LocalDate prevWeekEnd = prevWeekStart.plusDays(ChronoUnit.DAYS.between(weekStart, asOf));
        Map<String, BigDecimal> weekCur = totalsByCategory(entries, weekStart, asOf);
        Map<String, BigDecimal> weekPrev = totalsByCategory(entries, prevWeekStart, prevWeekEnd);
        BigDecimal weekTotal = sum(weekCur);
        BigDecimal weekPrevTotal = sum(weekPrev);
        List<CategoryBreakdown> weekCategories = breakdown(weekCur, weekPrev, weekTotal);
        WeekSummary week = new WeekSummary(weekStart, asOf, prevWeekStart, prevWeekEnd,
                scale2(weekTotal), scale2(weekPrevTotal),
                changePercent(weekTotal, weekPrevTotal), weekCategories);

        // What a normal week looks like: the four full weeks before this one
        Map<String, BigDecimal> trailing = totalsByCategory(
                entries, weekStart.minusWeeks(TRAILING_WEEKS), weekStart.minusDays(1));

        List<String> insights = buildInsights(currency, month, monthToDate, curTotal, prevTotal,
                categories, weekTotal, weekPrevTotal, weekCategories, trailing, skippedCurrencies);

        return new TrackerSummary(currency, month.toString(), monthToDate,
                curStart, curEnd, prevStart, prevEnd,
                scale2(curTotal), scale2(prevTotal), changePercent(curTotal, prevTotal),
                categories, week, insights, skippedCurrencies);
    }

    /** Monthly totals for the last N months (oldest first), with zero for months without spending. */
    public static List<MonthlyTotal> monthlyTotals(List<Entry> entries, String category,
                                                   YearMonth endMonth, int months, LocalDate asOf) {
        String wanted = (category == null || category.isBlank()) ? null : key(category);

        List<MonthlyTotal> result = new ArrayList<>();
        for (int i = months - 1; i >= 0; i--) {
            YearMonth ym = endMonth.minusMonths(i);
            BigDecimal total = BigDecimal.ZERO;
            for (Entry e : entries) {
                if (!YearMonth.from(e.date()).equals(ym)) {
                    continue;
                }
                if (wanted != null && !key(e.category()).equals(wanted)) {
                    continue;
                }
                total = total.add(e.amount());
            }
            result.add(new MonthlyTotal(ym.toString(), scale2(total), ym.atEndOfMonth().isBefore(asOf)));
        }
        return result;
    }

    // ---------- insights ----------

    private static List<String> buildInsights(String currency, YearMonth month, boolean monthToDate,
                                              BigDecimal curTotal, BigDecimal prevTotal,
                                              List<CategoryBreakdown> categories,
                                              BigDecimal weekTotal, BigDecimal weekPrevTotal,
                                              List<CategoryBreakdown> weekCategories,
                                              Map<String, BigDecimal> trailing,
                                              List<String> skippedCurrencies) {
        List<String> out = new ArrayList<>();
        String compareTo = monthToDate ? "the same days last month" : "the month before";

        // Overall month
        if (curTotal.signum() == 0) {
            out.add(monthToDate ? "No spending recorded so far this month."
                    : "No spending recorded in " + month + ".");
        } else {
            String lead = monthToDate
                    ? "You've spent " + fmt(currency, curTotal) + " so far this month"
                    : "You spent " + fmt(currency, curTotal) + " in " + month;
            BigDecimal pct = changePercent(curTotal, prevTotal);
            if (pct == null) {
                out.add(lead + ", with nothing recorded in " + compareTo + ".");
            } else if (pct.signum() == 0) {
                out.add(lead + ", the same as " + compareTo + ".");
            } else {
                out.add(lead + ", " + pct.abs().toPlainString() + "% "
                        + (pct.signum() > 0 ? "more" : "less") + " than " + compareTo
                        + " (" + fmt(currency, prevTotal) + ").");
            }

            // Biggest category
            CategoryBreakdown top = categories.get(0);
            out.add(pretty(top.category()) + " is your biggest category: "
                    + top.percentOfTotal().toPlainString() + "% of your spending "
                    + (monthToDate ? "so far this month." : "in " + month + "."));

            // Categories that moved a lot
            BigDecimal significance = MIN_DIFF_SHARE.multiply(curTotal.max(prevTotal));
            categories.stream()
                    .filter(c -> c.changePercent() != null
                            && c.amount().signum() > 0 && c.previousAmount().signum() > 0)
                    .filter(c -> c.changePercent().abs().compareTo(CATEGORY_CHANGE_PERCENT) >= 0)
                    .filter(c -> c.amount().subtract(c.previousAmount()).abs().compareTo(significance) >= 0)
                    .sorted(Comparator.comparing(
                            (CategoryBreakdown c) -> c.amount().subtract(c.previousAmount()).abs()).reversed())
                    .limit(MAX_CATEGORY_INSIGHTS)
                    .forEach(c -> out.add("You spent " + c.changePercent().abs().toPlainString() + "% "
                            + (c.changePercent().signum() > 0 ? "more" : "less") + " on "
                            + pretty(c.category()) + " than " + compareTo
                            + " (" + fmt(currency, c.amount()) + " vs " + fmt(currency, c.previousAmount()) + ")."));
        }

        // This week
        if (weekTotal.signum() > 0) {
            CategoryBreakdown weekTop = weekCategories.get(0);
            out.add("You spent " + fmt(currency, weekTop.amount()) + " on "
                    + pretty(weekTop.category()) + " this week.");

            BigDecimal weekSignificance = MIN_DIFF_SHARE.multiply(weekTotal.max(weekPrevTotal));
            weekCategories.stream()
                    .filter(c -> c.changePercent() != null
                            && c.amount().signum() > 0 && c.previousAmount().signum() > 0)
                    .filter(c -> c.changePercent().abs().compareTo(WEEK_CHANGE_PERCENT) >= 0)
                    .filter(c -> c.amount().subtract(c.previousAmount()).abs().compareTo(weekSignificance) >= 0)
                    .sorted(Comparator.comparing(
                            (CategoryBreakdown c) -> c.amount().subtract(c.previousAmount()).abs()).reversed())
                    .limit(MAX_WEEK_INSIGHTS)
                    .forEach(c -> out.add(pretty(c.category()) + " is "
                            + (c.changePercent().signum() > 0 ? "up " : "down ")
                            + c.changePercent().abs().toPlainString() + "% on the same days last week ("
                            + fmt(currency, c.amount()) + " vs " + fmt(currency, c.previousAmount()) + ")."));

            // Much higher than a usual week
            int anomalies = 0;
            for (CategoryBreakdown c : weekCategories) {
                if (anomalies >= MAX_WEEK_INSIGHTS) {
                    break;
                }
                if (c.amount().signum() <= 0) {
                    continue;
                }
                BigDecimal usual = trailing.getOrDefault(c.category(), BigDecimal.ZERO)
                        .divide(BigDecimal.valueOf(TRAILING_WEEKS), 2, RoundingMode.HALF_UP);
                if (usual.signum() <= 0) {
                    continue;
                }
                boolean muchHigher = c.amount().compareTo(usual.multiply(ANOMALY_RATIO)) >= 0;
                boolean meaningful = c.amount().compareTo(weekTotal.multiply(ANOMALY_MIN_SHARE)) >= 0;
                if (muchHigher && meaningful) {
                    BigDecimal ratio = c.amount().divide(usual, 1, RoundingMode.HALF_UP);
                    out.add("You spent " + ratio.toPlainString() + "x your usual weekly amount on "
                            + pretty(c.category()) + " this week (" + fmt(currency, c.amount())
                            + " vs usual " + fmt(currency, usual) + ").");
                    anomalies++;
                }
            }
        }

        if (!skippedCurrencies.isEmpty()) {
            out.add("Entries in " + String.join(", ", skippedCurrencies) + " were left out because this view is in "
                    + currency + ". Change the currency parameter to see them.");
        }
        return out;
    }

    // ---------- helpers ----------

    private static Map<String, BigDecimal> totalsByCategory(List<Entry> entries, LocalDate start, LocalDate end) {
        Map<String, BigDecimal> totals = new HashMap<>();
        for (Entry e : entries) {
            if (e.date().isBefore(start) || e.date().isAfter(end)) {
                continue;
            }
            totals.merge(key(e.category()), e.amount(), BigDecimal::add);
        }
        return totals;
    }

    private static List<CategoryBreakdown> breakdown(Map<String, BigDecimal> cur,
                                                     Map<String, BigDecimal> prev,
                                                     BigDecimal curTotal) {
        Set<String> names = new TreeSet<>(cur.keySet());
        names.addAll(prev.keySet());

        List<CategoryBreakdown> list = new ArrayList<>();
        for (String name : names) {
            BigDecimal amount = cur.getOrDefault(name, BigDecimal.ZERO);
            BigDecimal before = prev.getOrDefault(name, BigDecimal.ZERO);
            list.add(new CategoryBreakdown(name, scale2(amount), percentOf(amount, curTotal),
                    scale2(before), changePercent(amount, before)));
        }
        list.sort(Comparator.comparing(CategoryBreakdown::amount).reversed()
                .thenComparing(CategoryBreakdown::category));
        return list;
    }

    private static BigDecimal sum(Map<String, BigDecimal> totals) {
        return totals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal percentOf(BigDecimal amount, BigDecimal total) {
        if (total.signum() == 0) {
            return BigDecimal.ZERO.setScale(1);
        }
        return amount.multiply(HUNDRED).divide(total, 1, RoundingMode.HALF_UP);
    }

    /** Percentage change from previous to current, or null if there is no previous amount. */
    private static BigDecimal changePercent(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous).multiply(HUNDRED).divide(previous, 1, RoundingMode.HALF_UP);
    }

    private static LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static LocalDate earlier(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }

    private static LocalDate later(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private static BigDecimal scale2(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String key(String category) {
        return (category == null || category.isBlank())
                ? "UNCATEGORIZED" : category.trim().toUpperCase(Locale.ROOT);
    }

    private static String pretty(String category) {
        String s = category.replace('_', ' ').toLowerCase(Locale.ROOT).trim();
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String fmt(String currency, BigDecimal amount) {
        return String.format(Locale.ROOT, "%s %,.2f", currency, amount);
    }
}