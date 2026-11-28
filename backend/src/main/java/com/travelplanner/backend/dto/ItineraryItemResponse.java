package com.travelplanner.backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

public record ItineraryItemResponse(
        UUID id,
        String title,
        String description,
        String location,
        LocalDate dayDate,
        LocalTime startTime,
        String category,
        boolean completed,
        UUID createdBy,
        LocalDateTime createdAt) {
}
