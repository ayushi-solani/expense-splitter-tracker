package com.ayushi.expensetracker.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SplitCalculatorTest {

    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
    }

    @Test
    void equalSplitGivesLeftoverCentsToFirstPeopleAndSumsExactly() {
        Map<Long, BigDecimal> shares = SplitCalculator.splitEqually(
                new BigDecimal("100.00"), List.of(1L, 2L, 3L));

        assertMoney("33.34", shares.get(1L));
        assertMoney("33.33", shares.get(2L));
        assertMoney("33.33", shares.get(3L));

        BigDecimal sum = shares.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertMoney("100.00", sum);
    }

    @Test
    void itemizedSplitSharesExtraChargesProportionally() {
        // Pizza 300 shared by users 1 and 2, drink 100 for user 1 only, extra 40
        // Subtotals: user 1 = 250, user 2 = 150, so extra splits 25 and 15
        List<SplitCalculator.Item> items = List.of(
                new SplitCalculator.Item("Pizza", new BigDecimal("300.00"), List.of(1L, 2L)),
                new SplitCalculator.Item("Drink", new BigDecimal("100.00"), List.of(1L))
        );

        List<SplitCalculator.ShareLine> lines =
                SplitCalculator.splitItemized(items, new BigDecimal("40.00"));

        BigDecimal user1 = lines.stream().filter(l -> l.userId().equals(1L))
                .map(SplitCalculator.ShareLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal user2 = lines.stream().filter(l -> l.userId().equals(2L))
                .map(SplitCalculator.ShareLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);

        assertMoney("275.00", user1);
        assertMoney("165.00", user2);
        assertMoney("440.00", user1.add(user2));
    }

    @Test
    void rescaleKeepsProportionsAndSumsExactlyToTheNewTotal() {
        // Three equal shares of 10.00 rescaled to 100.00: the extra cent goes to the first line
        List<SplitCalculator.ShareLine> lines = List.of(
                new SplitCalculator.ShareLine(1L, new BigDecimal("10.00"), null),
                new SplitCalculator.ShareLine(2L, new BigDecimal("10.00"), null),
                new SplitCalculator.ShareLine(3L, new BigDecimal("10.00"), null)
        );

        List<SplitCalculator.ShareLine> result =
                SplitCalculator.rescale(lines, new BigDecimal("100.00"));

        assertMoney("33.34", result.get(0).amount());
        assertMoney("33.33", result.get(1).amount());
        assertMoney("33.33", result.get(2).amount());
    }

    @Test
    void rescaleAfterConversionStillAddsUpToTheConvertedTotal() {
        // 100.00 shared three ways, converted at 83.125 to 8312.50
        Map<Long, BigDecimal> shares = SplitCalculator.splitEqually(
                new BigDecimal("100.00"), List.of(1L, 2L, 3L));
        List<SplitCalculator.ShareLine> lines = shares.entrySet().stream()
                .map(e -> new SplitCalculator.ShareLine(e.getKey(), e.getValue(), null))
                .toList();

        List<SplitCalculator.ShareLine> result =
                SplitCalculator.rescale(lines, new BigDecimal("8312.50"));

        BigDecimal sum = result.stream().map(SplitCalculator.ShareLine::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertMoney("8312.50", sum);
    }
}