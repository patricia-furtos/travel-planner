package com.travelplanner.backend.controller;

import java.util.UUID;

import com.travelplanner.backend.dto.BudgetResponse;
import com.travelplanner.backend.dto.CreateExpenseRequest;
import com.travelplanner.backend.dto.ExpenseResponse;
import com.travelplanner.backend.service.BudgetService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/trips/{tripId}")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;

    @GetMapping("/budget")
    public BudgetResponse getBudget(
            @PathVariable UUID tripId,
            @AuthenticationPrincipal Jwt jwt) {
        return budgetService.getBudget(tripId, userIdFrom(jwt));
    }

    @PostMapping("/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponse addExpense(
            @PathVariable UUID tripId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody CreateExpenseRequest request) {
        return budgetService.addExpense(tripId, userIdFrom(jwt), request);
    }

    private UUID userIdFrom(Jwt jwt) {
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
