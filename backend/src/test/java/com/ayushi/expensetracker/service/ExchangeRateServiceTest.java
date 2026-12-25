package com.ayushi.expensetracker.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExchangeRateServiceTest {

    private final ExchangeRateService service = new ExchangeRateService("http://localhost:1");

    @Test
    void sameCurrencyNeedsNoRate() {
        BigDecimal rate = service.resolveRate("inr", "INR", LocalDate.now(), null);
        assertEquals(0, BigDecimal.ONE.compareTo(rate));
    }

    @Test
    void manualRateIsUsedWithoutCallingTheApi() {
        BigDecimal rate = service.resolveRate("USD", "INR", LocalDate.of(2026, 11, 3), new BigDecimal("83.25"));
        assertEquals(0, new BigDecimal("83.25").compareTo(rate));
    }

    @Test
    void rejectsNonPositiveManualRate() {
        assertThrows(IllegalArgumentException.class,
                () -> service.resolveRate("USD", "INR", LocalDate.now(), BigDecimal.ZERO));
    }

    @Test
    void rejectsInvalidCurrencyCode() {
        assertThrows(IllegalArgumentException.class,
                () -> service.resolveRate("RUPEES", "INR", LocalDate.now(), null));
    }
}