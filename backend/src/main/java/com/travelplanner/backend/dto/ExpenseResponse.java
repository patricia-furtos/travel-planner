package com.travelplanner.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ExpenseResponse(
        UUID id,
        String description,
        BigDecimal amount,
        String currency,
        BigDecimal baseAmount,
        BigDecimal exchangeRate,
        LocalDate exchangeRateDate,
        LocalDateTime createdAt,
        UUID paidById,
        String paidByName,
        List<ExpenseShareResponse> shares) {
}
