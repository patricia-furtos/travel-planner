package com.travelplanner.backend.controller;

import java.util.List;
import java.util.UUID;

import com.travelplanner.backend.dto.ChecklistItemResponse;
import com.travelplanner.backend.dto.CreateChecklistItemRequest;
import com.travelplanner.backend.service.ChecklistService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/trips/{tripId}/checklist")
@RequiredArgsConstructor
public class ChecklistController {

    private final ChecklistService checklistService;

    @GetMapping
    public List<ChecklistItemResponse> getItems(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId) {
        return checklistService.getItems(userIdFrom(jwt), tripId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChecklistItemResponse addItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @RequestBody CreateChecklistItemRequest request) {
        return checklistService.addItem(userIdFrom(jwt), tripId, request);
    }

    @PatchMapping("/{itemId}/toggle")
    public ChecklistItemResponse toggleItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @PathVariable UUID itemId) {
        return checklistService.toggleItem(userIdFrom(jwt), tripId, itemId);
    }

    @PatchMapping("/{itemId}/claim")
    public ChecklistItemResponse claimItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @PathVariable UUID itemId) {
        return checklistService.claimItem(userIdFrom(jwt), tripId, itemId);
    }

    @DeleteMapping("/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @PathVariable UUID itemId) {
        checklistService.deleteItem(userIdFrom(jwt), tripId, itemId);
    }

    private UUID userIdFrom(Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Autentificarea este obligatorie.");
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Token Supabase invalid.",
                    exception);
        }
    }
}
