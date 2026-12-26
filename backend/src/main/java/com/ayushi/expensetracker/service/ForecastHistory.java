package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.TrendResponse.MonthlyTotal;

import java.util.ArrayList;
import java.util.List;

/**
 * Picks the months a forecast should learn from: only complete months, and not the empty
 * stretch before the person started tracking (those zeros would look like growth).
 */
public final class ForecastHistory {

    private ForecastHistory() {}

    public static List<MonthlyTotal> prepare(List<MonthlyTotal> months) {
        List<MonthlyTotal> complete = months.stream().filter(MonthlyTotal::complete).toList();

        int first = 0;
        while (first < complete.size() && complete.get(first).amount().signum() == 0) {
            first++;
        }
        return new ArrayList<>(complete.subList(first, complete.size()));
    }
}