package com.travelplanner.backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record TripDetailsResponse(
        UUID id,
        String name,
        String destination,
        String baseCurrency,
        LocalDate startDate,
        LocalDate endDate,
        String inviteCode,
        UUID ownerId,
        String ownerName,
        int memberCount,
        LocalDateTime createdAt,
        List<TripMemberResponse> members) {
}
