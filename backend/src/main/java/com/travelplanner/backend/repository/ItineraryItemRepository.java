package com.travelplanner.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.travelplanner.backend.model.ItineraryItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItineraryItemRepository extends JpaRepository<ItineraryItem, UUID> {

    List<ItineraryItem> findAllByTrip_IdOrderByDayDateAscStartTimeAsc(UUID tripId);

    Optional<ItineraryItem> findByIdAndTrip_Id(UUID itemId, UUID tripId);
}
