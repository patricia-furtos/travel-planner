package com.travelplanner.backend.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record ExpenseShareResponse(
        UUID userId,
        String userName,
        BigDecimal amount) {
}
