package com.travelplanner.backend.service;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.travelplanner.backend.dto.CreateItineraryItemRequest;
import com.travelplanner.backend.dto.ItineraryItemResponse;
import com.travelplanner.backend.model.ItineraryItem;
import com.travelplanner.backend.model.Trip;
import com.travelplanner.backend.model.User;
import com.travelplanner.backend.repository.ItineraryItemRepository;
import com.travelplanner.backend.repository.TripMemberRepository;
import com.travelplanner.backend.repository.TripRepository;
import com.travelplanner.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ItineraryService {

    private static final Set<String> CATEGORIES = Set.of(
            "FLIGHT",
            "ACCOMMODATION",
            "ACTIVITY",
            "FOOD",
            "OTHER");

    private final ItineraryItemRepository itineraryItemRepository;
    private final TripMemberRepository tripMemberRepository;
    private final TripRepository tripRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<ItineraryItemResponse> getItems(UUID userId, UUID tripId) {
        requireMemberTrip(userId, tripId);
        return itineraryItemRepository.findAllByTrip_IdOrderByDayDateAscStartTimeAsc(tripId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ItineraryItemResponse addItem(UUID userId, UUID tripId, CreateItineraryItemRequest request) {
        Trip trip = requireMemberTrip(userId, tripId);
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Titlul activității este obligatoriu.");
        }
        if (request.dayDate() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data activității este obligatorie.");
        }

        String category = request.category() == null || request.category().isBlank()
                ? "OTHER"
                : request.category().trim().toUpperCase(Locale.ROOT);
        if (!CATEGORIES.contains(category)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Categoria activității nu este validă.");
        }
        User creator = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Utilizatorul nu este sincronizat cu backend-ul."));

        ItineraryItem item = new ItineraryItem(
                trip,
                request.title().trim(),
                normalizeOptionalText(request.description()),
                normalizeOptionalText(request.location()),
                request.dayDate(),
                request.startTime(),
                category,
                creator);
        return toResponse(itineraryItemRepository.save(item));
    }

    @Transactional
    public ItineraryItemResponse toggleItem(UUID userId, UUID tripId, UUID itemId) {
        requireMemberTrip(userId, tripId);
        ItineraryItem item = findItem(tripId, itemId);
        item.toggleCompleted();
        return toResponse(itineraryItemRepository.save(item));
    }

    @Transactional
    public void deleteItem(UUID userId, UUID tripId, UUID itemId) {
        requireMemberTrip(userId, tripId);
        itineraryItemRepository.delete(findItem(tripId, itemId));
    }

    private Trip requireMemberTrip(UUID userId, UUID tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Nu am găsit această excursie."));
        if (!tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Nu ai acces la această excursie.");
        }
        return trip;
    }

    private ItineraryItem findItem(UUID tripId, UUID itemId) {
        return itineraryItemRepository.findByIdAndTrip_Id(itemId, tripId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Nu am găsit această activitate."));
    }

    private String normalizeOptionalText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ItineraryItemResponse toResponse(ItineraryItem item) {
        return new ItineraryItemResponse(
                item.getId(),
                item.getTitle(),
                item.getDescription(),
                item.getLocation(),
                item.getDayDate(),
                item.getStartTime(),
                item.getCategory(),
                item.isCompleted(),
                item.getCreatedBy().getId(),
                item.getCreatedAt());
    }
}
