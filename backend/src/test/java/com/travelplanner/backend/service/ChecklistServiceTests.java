package com.travelplanner.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ChecklistServiceTests {

    @Mock
    private ChecklistItemRepository checklistItemRepository;

    @Mock
    private TripMemberRepository tripMemberRepository;

    @Mock
    private TripRepository tripRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ChecklistService checklistService;

    @Test
    void addItemTrimsTitleAndSetsCreatorAndAssignee() {
        UUID userId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID assigneeId = UUID.randomUUID();
        User user = new User(userId, "member@example.com", "Trip Member", null);
        User assignee = new User(assigneeId, "assignee@example.com", "Assignee", null);
        Trip trip = new Trip("Weekend", null, null, null, "ABCD2345EF", user);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)).thenReturn(true);
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, assigneeId)).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.findById(assigneeId)).thenReturn(Optional.of(assignee));
        when(checklistItemRepository.save(any(ChecklistItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ChecklistItemResponse created = checklistService.addItem(
                userId,
                tripId,
                new CreateChecklistItemRequest("  Pașaport  ", assigneeId));

        assertThat(created.title()).isEqualTo("Pașaport");
        assertThat(created.completed()).isFalse();
        assertThat(created.createdBy()).isEqualTo(userId);
        assertThat(created.createdByName()).isEqualTo("Trip Member");
        assertThat(created.assignedToId()).isEqualTo(assigneeId);
        assertThat(created.assignedToName()).isEqualTo("Assignee");
    }

    @Test
    void addItemRejectsBlankTitle() {
        UUID userId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        User user = new User(userId, "member@example.com", "Trip Member", null);
        Trip trip = new Trip("Weekend", null, null, null, "ABCD2345EF", user);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)).thenReturn(true);

        assertThatThrownBy(() -> checklistService.addItem(
                userId,
                tripId,
                new CreateChecklistItemRequest("  ", null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(checklistItemRepository, never()).save(any(ChecklistItem.class));
    }

    @Test
    void addItemRejectsAssigneeWhoIsNotATripMember() {
        UUID userId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID assigneeId = UUID.randomUUID();
        User user = new User(userId, "member@example.com", "Trip Member", null);
        Trip trip = new Trip("Weekend", null, null, null, "ABCD2345EF", user);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)).thenReturn(true);
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, assigneeId)).thenReturn(false);

        assertThatThrownBy(() -> checklistService.addItem(
                userId,
                tripId,
                new CreateChecklistItemRequest("Pașaport", assigneeId)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(checklistItemRepository, never()).save(any(ChecklistItem.class));
    }

    @Test
    void toggleItemChangesCompletionStateForTripMember() {
        UUID userId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        User user = new User(userId, "member@example.com", "Trip Member", null);
        Trip trip = new Trip("Weekend", null, null, null, "ABCD2345EF", user);
        ChecklistItem item = new ChecklistItem(trip, "Pașaport", user, null);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)).thenReturn(true);
        when(checklistItemRepository.findByIdAndTrip_Id(item.getId(), tripId)).thenReturn(Optional.of(item));
        when(checklistItemRepository.save(item)).thenReturn(item);

        ChecklistItemResponse updated = checklistService.toggleItem(userId, tripId, item.getId());

        assertThat(updated.completed()).isTrue();
    }

    @Test
    void claimItemAssignsCurrentUserAndReleasesItemsAlreadyAssignedToThem() {
        UUID userId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        User user = new User(userId, "member@example.com", "Trip Member", null);
        Trip trip = new Trip("Weekend", null, null, null, "ABCD2345EF", user);
        ChecklistItem item = new ChecklistItem(trip, "Pașaport", user, null);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(checklistItemRepository.findByIdAndTrip_Id(item.getId(), tripId)).thenReturn(Optional.of(item));
        when(checklistItemRepository.save(item)).thenReturn(item);

        ChecklistItemResponse claimed = checklistService.claimItem(userId, tripId, item.getId());

        assertThat(claimed.assignedToId()).isEqualTo(userId);
        assertThat(claimed.assignedToName()).isEqualTo("Trip Member");

        ChecklistItemResponse released = checklistService.claimItem(userId, tripId, item.getId());

        assertThat(released.assignedToId()).isNull();
        assertThat(released.assignedToName()).isNull();
    }

    @Test
    void nonMemberCannotReadOrAddChecklistItems() {
        UUID userId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        User owner = new User(UUID.randomUUID(), "owner@example.com", "Owner", null);
        Trip trip = new Trip("Weekend", null, null, null, "ABCD2345EF", owner);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)).thenReturn(false);

        assertThatThrownBy(() -> checklistService.getItems(userId, tripId))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThatThrownBy(() -> checklistService.addItem(
                userId,
                tripId,
                new CreateChecklistItemRequest("Pașaport", null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        verify(checklistItemRepository, never()).save(any(ChecklistItem.class));
    }
}
