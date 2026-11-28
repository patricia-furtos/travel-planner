package com.travelplanner.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ItineraryServiceTests {

    @Mock
    private ItineraryItemRepository itineraryItemRepository;

    @Mock
    private TripMemberRepository tripMemberRepository;

    @Mock
    private TripRepository tripRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ItineraryService itineraryService;

    @Test
    void addItemNormalizesFieldsAndDefaultsCategory() {
        UUID userId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        User user = new User(userId, "member@example.com", "Trip Member", null);
        Trip trip = new Trip("Weekend", null, null, null, "ABCD2345EF", user);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itineraryItemRepository.save(any(ItineraryItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ItineraryItemResponse created = itineraryService.addItem(
                userId,
                tripId,
                new CreateItineraryItemRequest(
                        "  Visit museum  ",
                        "  Book tickets  ",
                        "  City centre  ",
                        LocalDate.parse("2026-07-14"),
                        LocalTime.parse("10:30"),
                        null));

        assertThat(created.title()).isEqualTo("Visit museum");
        assertThat(created.description()).isEqualTo("Book tickets");
        assertThat(created.location()).isEqualTo("City centre");
        assertThat(created.category()).isEqualTo("OTHER");
        assertThat(created.completed()).isFalse();
        assertThat(created.createdBy()).isEqualTo(userId);
    }

    @Test
    void toggleItemChangesCompletionStateForTripMember() {
        UUID userId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        User user = new User(userId, "member@example.com", "Trip Member", null);
        Trip trip = new Trip("Weekend", null, null, null, "ABCD2345EF", user);
        ItineraryItem item = new ItineraryItem(
                trip,
                "Visit museum",
                null,
                null,
                LocalDate.parse("2026-07-14"),
                null,
                "ACTIVITY",
                user);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)).thenReturn(true);
        when(itineraryItemRepository.findByIdAndTrip_Id(item.getId(), tripId)).thenReturn(Optional.of(item));
        when(itineraryItemRepository.save(item)).thenReturn(item);

        ItineraryItemResponse updated = itineraryService.toggleItem(userId, tripId, item.getId());

        assertThat(updated.completed()).isTrue();
    }

    @Test
    void nonMemberCannotReadOrChangeAnItinerary() {
        UUID userId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        User owner = new User(UUID.randomUUID(), "owner@example.com", "Owner", null);
        Trip trip = new Trip("Weekend", null, null, null, "ABCD2345EF", owner);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)).thenReturn(false);

        assertThatThrownBy(() -> itineraryService.getItems(userId, tripId))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThatThrownBy(() -> itineraryService.addItem(
                userId,
                tripId,
                new CreateItineraryItemRequest(
                        "Visit museum", null, null, LocalDate.parse("2026-07-14"), null, "ACTIVITY")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
    }
}
