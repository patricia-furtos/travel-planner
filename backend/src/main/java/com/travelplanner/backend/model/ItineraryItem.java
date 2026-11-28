package com.travelplanner.backend.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "itinerary_items")
@Getter
@NoArgsConstructor
public class ItineraryItem {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @Column(nullable = false)
    private String title;

    private String description;

    private String location;

    @Column(name = "day_date", nullable = false)
    private LocalDate dayDate;

    private LocalTime startTime;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private boolean completed = false;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public ItineraryItem(
            Trip trip,
            String title,
            String description,
            String location,
            LocalDate dayDate,
            LocalTime startTime,
            String category,
            User createdBy) {
        this.id = UUID.randomUUID();
        this.trip = trip;
        this.title = title;
        this.description = description;
        this.location = location;
        this.dayDate = dayDate;
        this.startTime = startTime;
        this.category = category;
        this.createdBy = createdBy;
        this.createdAt = LocalDateTime.now();
    }

    public void toggleCompleted() {
        completed = !completed;
    }
}
