package com.ayushi.expensetracker.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// amount and currency are in the group's currency. original* is what was actually paid.
public record SettlementResponse(Long id, String fromEmail, String toEmail,
                                 BigDecimal amount, String currency,
                                 BigDecimal originalAmount, String originalCurrency,
                                 BigDecimal exchangeRate, LocalDateTime settledAt) {
}