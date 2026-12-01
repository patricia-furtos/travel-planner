package com.travelplanner.backend.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public record CreateItineraryItemRequest(
        String title,
        String description,
        String location,
        LocalDate dayDate,
        LocalTime startTime,
        String category) {
}
