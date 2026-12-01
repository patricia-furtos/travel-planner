package com.travelplanner.backend.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record MemberBalanceResponse(
        UUID userId,
        String userName,
        BigDecimal paid,
        BigDecimal owed,
        BigDecimal balance) {
}
