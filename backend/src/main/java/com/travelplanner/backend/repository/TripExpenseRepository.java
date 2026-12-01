package com.travelplanner.backend.repository;

import java.util.List;
import java.util.UUID;

import com.travelplanner.backend.model.TripExpense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripExpenseRepository extends JpaRepository<TripExpense, UUID> {

    @Query("""
            select distinct expense
            from TripExpense expense
            join fetch expense.paidBy
            left join fetch expense.shares share
            left join fetch share.user
            where expense.trip.id = :tripId
            order by expense.createdAt desc
            """)
    List<TripExpense> findAllForTrip(@Param("tripId") UUID tripId);
}
