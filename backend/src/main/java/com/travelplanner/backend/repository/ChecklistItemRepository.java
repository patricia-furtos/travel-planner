package com.travelplanner.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.travelplanner.backend.model.ChecklistItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChecklistItemRepository extends JpaRepository<ChecklistItem, UUID> {

    List<ChecklistItem> findAllByTrip_IdOrderByCreatedAtAsc(UUID tripId);

    Optional<ChecklistItem> findByIdAndTrip_Id(UUID itemId, UUID tripId);
}
