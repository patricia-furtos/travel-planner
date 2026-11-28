package com.travelplanner.backend.dto;

import java.math.BigDecimal;

public record CreateExpenseRequest(
        String description,
        BigDecimal amount,
        String currency) {
}
