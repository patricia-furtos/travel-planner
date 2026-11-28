package com.travelplanner.backend.controller;

import java.util.List;
import java.util.UUID;

import com.travelplanner.backend.dto.CreateItineraryItemRequest;
import com.travelplanner.backend.dto.ItineraryItemResponse;
import com.travelplanner.backend.service.ItineraryService;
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
@RequestMapping("/api/trips/{tripId}/itinerary")
@RequiredArgsConstructor
public class ItineraryController {

    private final ItineraryService itineraryService;

    @GetMapping
    public List<ItineraryItemResponse> getItems(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId) {
        return itineraryService.getItems(userIdFrom(jwt), tripId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ItineraryItemResponse addItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @RequestBody CreateItineraryItemRequest request) {
        return itineraryService.addItem(userIdFrom(jwt), tripId, request);
    }

    @PatchMapping("/{itemId}/toggle")
    public ItineraryItemResponse toggleItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @PathVariable UUID itemId) {
        return itineraryService.toggleItem(userIdFrom(jwt), tripId, itemId);
    }

    @DeleteMapping("/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @PathVariable UUID itemId) {
        itineraryService.deleteItem(userIdFrom(jwt), tripId, itemId);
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
