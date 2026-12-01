package com.travelplanner.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.travelplanner.backend.dto.BudgetResponse;
import com.travelplanner.backend.dto.CreateExpenseRequest;
import com.travelplanner.backend.dto.ExpenseResponse;
import com.travelplanner.backend.model.Trip;
import com.travelplanner.backend.model.TripExpense;
import com.travelplanner.backend.model.TripMember;
import com.travelplanner.backend.model.User;
import com.travelplanner.backend.repository.TripExpenseRepository;
import com.travelplanner.backend.repository.TripMemberRepository;
import com.travelplanner.backend.repository.TripRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class BudgetServiceTests {

    @Mock
    private TripRepository tripRepository;

    @Mock
    private TripMemberRepository tripMemberRepository;

    @Mock
    private TripExpenseRepository tripExpenseRepository;

    @Mock
    private CurrencyConversionService currencyConversionService;

    @InjectMocks
    private BudgetService budgetService;

    private User payer;
    private Trip trip;

    @BeforeEach
    void setUp() {
        payer = new User(UUID.randomUUID(), "payer@example.com", "Payer", null);
        User secondMember = new User(UUID.randomUUID(), "second@example.com", "Second", null);
        User thirdMember = new User(UUID.randomUUID(), "third@example.com", "Third", null);
        trip = new Trip("Weekend", null, null, null, "ABCD2345EF", payer, "EUR");
        trip.addMember(payer);
        trip.addMember(secondMember);
        trip.addMember(thirdMember);
    }

    @Test
    void addExpenseConvertsForeignCurrencyAndSplitsAllCentsAcrossMembers() {
        stubTripMembership(trip);
        when(tripMemberRepository.findAllByTrip_IdOrderByJoinedAtAsc(trip.getId()))
                .thenReturn(trip.getMembers());
        when(currencyConversionService.normalizeCurrency("USD")).thenReturn("USD");
        when(currencyConversionService.getRate("USD", "EUR"))
                .thenReturn(new CurrencyConversionService.RateQuote(
                        new BigDecimal("0.9"), LocalDate.parse("2026-11-27")));
        when(tripExpenseRepository.save(any(TripExpense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExpenseResponse response = budgetService.addExpense(
                trip.getId(),
                payer.getId(),
                new CreateExpenseRequest("Dinner", new BigDecimal("100.01"), "USD"));

        assertThat(response.currency()).isEqualTo("USD");
        assertThat(response.amount()).isEqualByComparingTo("100.01");
        assertThat(response.baseAmount()).isEqualByComparingTo("90.01");
        assertThat(response.exchangeRate()).isEqualByComparingTo("0.9");
        assertThat(response.exchangeRateDate()).isEqualTo(LocalDate.parse("2026-11-27"));
        assertThat(response.shares()).hasSize(3);
        assertThat(response.shares())
                .extracting(share -> share.amount())
                .containsExactlyInAnyOrder(
                        new BigDecimal("30.01"),
                        new BigDecimal("30.00"),
                        new BigDecimal("30.00"));
    }

    @Test
    void addExpenseUsesTheBaseCurrenciesMinorUnit() {
        Trip jpyTrip = new Trip("Tokyo", null, null, null, "EFGH2345JK", payer, "JPY");
        trip.getMembers().stream()
                .map(TripMember::getUser)
                .forEach(jpyTrip::addMember);
        stubTripMembership(jpyTrip);
        when(tripMemberRepository.findAllByTrip_IdOrderByJoinedAtAsc(jpyTrip.getId()))
                .thenReturn(jpyTrip.getMembers());
        when(currencyConversionService.normalizeCurrency("USD")).thenReturn("USD");
        when(currencyConversionService.getRate("USD", "JPY"))
                .thenReturn(new CurrencyConversionService.RateQuote(
                        new BigDecimal("150"), LocalDate.parse("2026-11-27")));
        when(tripExpenseRepository.save(any(TripExpense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExpenseResponse response = budgetService.addExpense(
                jpyTrip.getId(),
                payer.getId(),
                new CreateExpenseRequest("Train", BigDecimal.ONE, "USD"));

        assertThat(response.baseAmount()).isEqualByComparingTo("150");
        assertThat(response.shares())
                .extracting(share -> share.amount())
                .containsExactlyInAnyOrder(
                        new BigDecimal("50"),
                        new BigDecimal("50"),
                        new BigDecimal("50"));
    }

    @Test
    void getBudgetCalculatesMinimalSettlementTransfers() {
        stubTripMembership(trip);
        when(tripMemberRepository.findAllByTrip_IdOrderByJoinedAtAsc(trip.getId()))
                .thenReturn(trip.getMembers());
        when(currencyConversionService.normalizeCurrency("EUR")).thenReturn("EUR");
        when(currencyConversionService.getRate("EUR", "EUR"))
                .thenReturn(new CurrencyConversionService.RateQuote(
                        BigDecimal.ONE, LocalDate.parse("2026-11-28")));
        when(tripExpenseRepository.save(any(TripExpense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        ExpenseResponse created = budgetService.addExpense(
                trip.getId(),
                payer.getId(),
                new CreateExpenseRequest("Hotel", new BigDecimal("90.00"), "EUR"));
        ArgumentCaptor<TripExpense> expenseCaptor = ArgumentCaptor.forClass(TripExpense.class);
        verify(tripExpenseRepository).save(expenseCaptor.capture());
        when(tripExpenseRepository.findAllForTrip(trip.getId()))
                .thenReturn(List.of(expenseCaptor.getValue()));

        BudgetResponse budget = budgetService.getBudget(trip.getId(), payer.getId());

        assertThat(created.baseAmount()).isEqualByComparingTo("90.00");
        assertThat(budget.settlements()).hasSize(2);
        assertThat(budget.settlements())
                .extracting(settlement -> settlement.amount())
                .containsExactly(new BigDecimal("30.00"), new BigDecimal("30.00"));
        assertThat(budget.settlements())
                .allSatisfy(settlement -> assertThat(settlement.toUserId()).isEqualTo(payer.getId()));
    }

    @Test
    void addExpenseRejectsNonPositiveAmountsBeforeFetchingExchangeRates() {
        stubTripMembership(trip);
        assertThatThrownBy(() -> budgetService.addExpense(
                trip.getId(),
                payer.getId(),
                new CreateExpenseRequest("Invalid", BigDecimal.ZERO, "EUR")))
                .isInstanceOf(ResponseStatusException.class);

        verify(currencyConversionService, never()).getRate(any(), any());
        verify(tripExpenseRepository, never()).save(any(TripExpense.class));
    }

    private void stubTripMembership(Trip targetTrip) {
        when(tripRepository.findById(targetTrip.getId())).thenReturn(Optional.of(targetTrip));
        when(tripMemberRepository.existsByTrip_IdAndUser_Id(targetTrip.getId(), payer.getId())).thenReturn(true);
    }
}
