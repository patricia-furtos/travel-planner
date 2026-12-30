package com.travelplanner.backend.dto;

import java.util.UUID;

public record CreateChecklistItemRequest(String title, UUID assignedToId) {
}
