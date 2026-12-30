package com.travelplanner.backend.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record ChecklistItemResponse(
        UUID id,
        String title,
        boolean completed,
        UUID createdBy,
        LocalDateTime createdAt) {
}
