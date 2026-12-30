package com.travelplanner.backend.service;

import java.util.List;
import java.util.UUID;

import com.travelplanner.backend.dto.ChecklistItemResponse;
import com.travelplanner.backend.dto.CreateChecklistItemRequest;
import com.travelplanner.backend.model.ChecklistItem;
import com.travelplanner.backend.model.Trip;
import com.travelplanner.backend.model.User;
import com.travelplanner.backend.repository.ChecklistItemRepository;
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
public class ChecklistService {

    private final ChecklistItemRepository checklistItemRepository;
    private final TripMemberRepository tripMemberRepository;
    private final TripRepository tripRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<ChecklistItemResponse> getItems(UUID userId, UUID tripId) {
        requireMemberTrip(userId, tripId);
        return checklistItemRepository.findAllByTrip_IdOrderByCreatedAtAsc(tripId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ChecklistItemResponse addItem(UUID userId, UUID tripId, CreateChecklistItemRequest request) {
        Trip trip = requireMemberTrip(userId, tripId);
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Denumirea obiectului este obligatorie.");
        }
        User assignedTo = null;
        if (request.assignedToId() != null) {
            if (!tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, request.assignedToId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Responsabilul trebuie să fie membru al excursiei.");
            }
            assignedTo = userRepository.findById(request.assignedToId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Utilizatorul desemnat nu este sincronizat cu backend-ul."));
        }
        User creator = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Utilizatorul nu este sincronizat cu backend-ul."));

        ChecklistItem item = new ChecklistItem(trip, request.title().trim(), creator, assignedTo);
        return toResponse(checklistItemRepository.save(item));
    }

    @Transactional
    public ChecklistItemResponse toggleItem(UUID userId, UUID tripId, UUID itemId) {
        requireMemberTrip(userId, tripId);
        ChecklistItem item = findItem(tripId, itemId);
        item.toggleCompleted();
        return toResponse(checklistItemRepository.save(item));
    }

    @Transactional
    public ChecklistItemResponse claimItem(UUID userId, UUID tripId, UUID itemId) {
        requireMemberTrip(userId, tripId);
        ChecklistItem item = findItem(tripId, itemId);
        User currentUser = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Utilizatorul nu este sincronizat cu backend-ul."));
        boolean alreadyAssignedToCurrentUser = item.getAssignedTo() != null
                && userId.equals(item.getAssignedTo().getId());
        item.assignTo(alreadyAssignedToCurrentUser ? null : currentUser);
        return toResponse(checklistItemRepository.save(item));
    }

    @Transactional
    public void deleteItem(UUID userId, UUID tripId, UUID itemId) {
        requireMemberTrip(userId, tripId);
        checklistItemRepository.delete(findItem(tripId, itemId));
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

    private ChecklistItem findItem(UUID tripId, UUID itemId) {
        return checklistItemRepository.findByIdAndTrip_Id(itemId, tripId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Nu am găsit acest obiect din checklist."));
    }

    private ChecklistItemResponse toResponse(ChecklistItem item) {
        return new ChecklistItemResponse(
                item.getId(),
                item.getTitle(),
                item.isCompleted(),
                item.getCreatedBy().getId(),
                displayName(item.getCreatedBy()),
                item.getAssignedTo() == null ? null : item.getAssignedTo().getId(),
                item.getAssignedTo() == null ? null : displayName(item.getAssignedTo()),
                item.getCreatedAt());
    }

    private String displayName(User user) {
        return user.getFullName() == null || user.getFullName().isBlank()
                ? user.getEmail()
                : user.getFullName();
    }
}
