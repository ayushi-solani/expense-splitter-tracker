package com.ayushi.expensetracker.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SettlementResponse(Long id, String fromEmail, String toEmail,
                                 BigDecimal amount, LocalDateTime settledAt) {
}