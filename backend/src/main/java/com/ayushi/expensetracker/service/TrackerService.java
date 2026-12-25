package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.TrackerSummary;
import com.ayushi.expensetracker.dto.TrendResponse;
import com.ayushi.expensetracker.entity.Expense;
import com.ayushi.expensetracker.entity.ExpenseSplit;
import com.ayushi.expensetracker.entity.User;
import com.ayushi.expensetracker.repository.ExpenseRepository;
import com.ayushi.expensetracker.repository.ExpenseSplitRepository;
import com.ayushi.expensetracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

@Service
public class TrackerService {

    private static final int MAX_TREND_MONTHS = 24;

    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final ExpenseSplitRepository expenseSplitRepository;

    public TrackerService(UserRepository userRepository,
                          ExpenseRepository expenseRepository,
                          ExpenseSplitRepository expenseSplitRepository) {
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
        this.expenseSplitRepository = expenseSplitRepository;
    }

    @Transactional(readOnly = true)
    public TrackerSummary getSummary(String email, YearMonth month, LocalDate asOf, String currency) {
        User user = findUser(email);
        LocalDate today = asOf != null ? asOf : LocalDate.now();
        YearMonth ym = month != null ? month : YearMonth.from(today);
        String code = normalizeCurrency(currency);

        SpendingAnalyzer.Range range = SpendingAnalyzer.neededRange(ym, today);
        Set<String> skipped = new TreeSet<>();
        List<SpendingAnalyzer.Entry> entries = loadEntries(user.getId(), range.start(), range.end(), code, skipped);

        return SpendingAnalyzer.summarize(entries, ym, today, code, new ArrayList<>(skipped));
    }

    @Transactional(readOnly = true)
    public TrendResponse getTrend(String email, int months, String category, LocalDate asOf, String currency) {
        if (months < 1 || months > MAX_TREND_MONTHS) {
            throw new IllegalArgumentException("months must be between 1 and " + MAX_TREND_MONTHS);
        }
        User user = findUser(email);
        LocalDate today = asOf != null ? asOf : LocalDate.now();
        String code = normalizeCurrency(currency);

        YearMonth endMonth = YearMonth.from(today);
        LocalDate start = endMonth.minusMonths(months - 1L).atDay(1);
        LocalDate end = endMonth.atEndOfMonth();

        Set<String> skipped = new TreeSet<>();
        List<SpendingAnalyzer.Entry> entries = loadEntries(user.getId(), start, end, code, skipped);

        boolean hasCategory = category != null && !category.isBlank();
        return new TrendResponse(
                code,
                hasCategory ? category.trim().toUpperCase(Locale.ROOT) : null,
                SpendingAnalyzer.monthlyTotals(entries, category, endMonth, months, today),
                new ArrayList<>(skipped));
    }

    /**
     * Your spending = your personal expenses in full, plus your share of group expenses.
     * (A group expense you paid for others does not count as your own spending.)
     */
    private List<SpendingAnalyzer.Entry> loadEntries(Long userId, LocalDate start, LocalDate end,
                                                     String currency, Set<String> skipped) {
        List<SpendingAnalyzer.Entry> entries = new ArrayList<>();

        for (Expense e : expenseRepository.findByPaidByIdAndGroupIsNullAndExpenseDateBetween(userId, start, end)) {
            addEntry(entries, skipped, currency, e.getExpenseDate(), e.getCategory(), e.getAmount(), e.getCurrency());
        }
        for (ExpenseSplit s : expenseSplitRepository.findByUserIdAndExpense_ExpenseDateBetween(userId, start, end)) {
            Expense e = s.getExpense();
            addEntry(entries, skipped, currency, e.getExpenseDate(), e.getCategory(), s.getShareAmount(), e.getCurrency());
        }
        return entries;
    }

    private void addEntry(List<SpendingAnalyzer.Entry> entries, Set<String> skipped, String wanted,
                          LocalDate date, String category, BigDecimal amount, String entryCurrency) {
        String code = entryCurrency == null ? wanted : entryCurrency.toUpperCase(Locale.ROOT);
        if (!code.equals(wanted)) {
            skipped.add(code);
            return;
        }
        entries.add(new SpendingAnalyzer.Entry(date, category, amount));
    }

    private String normalizeCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            return "INR";
        }
        String code = currency.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Invalid currency code: " + currency);
        }
        return code;
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}