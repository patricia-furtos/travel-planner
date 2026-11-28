package com.travelplanner.backend.dto;

import java.util.UUID;

public record TripMemberResponse(
        UUID id,
        String fullName,
        String email) {
}
