package com.travelplanner.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.travelplanner.backend.dto.BudgetResponse;
import com.travelplanner.backend.dto.CreateExpenseRequest;
import com.travelplanner.backend.dto.ExpenseResponse;
import com.travelplanner.backend.dto.ExpenseShareResponse;
import com.travelplanner.backend.dto.MemberBalanceResponse;
import com.travelplanner.backend.dto.SettlementResponse;
import com.travelplanner.backend.model.ExpenseShare;
import com.travelplanner.backend.model.Trip;
import com.travelplanner.backend.model.TripExpense;
import com.travelplanner.backend.model.TripMember;
import com.travelplanner.backend.model.User;
import com.travelplanner.backend.repository.TripExpenseRepository;
import com.travelplanner.backend.repository.TripMemberRepository;
import com.travelplanner.backend.repository.TripRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class BudgetService {

    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final TripExpenseRepository tripExpenseRepository;
    private final CurrencyConversionService currencyConversionService;

    @Transactional(readOnly = true)
    public BudgetResponse getBudget(UUID tripId, UUID userId) {
        Trip trip = requireTripMember(tripId, userId);
        List<TripMember> members = tripMemberRepository.findAllByTrip_IdOrderByJoinedAtAsc(tripId);
        List<TripExpense> expenses = tripExpenseRepository.findAllForTrip(tripId);
        int fractionDigits = fractionDigits(trip.getBaseCurrency());
        Map<UUID, Balance> balances = initializeBalances(members, fractionDigits);

        for (TripExpense expense : expenses) {
            balances.get(expense.getPaidBy().getId()).paid =
                    balances.get(expense.getPaidBy().getId()).paid.add(expense.getBaseAmount());
            for (ExpenseShare share : expense.getShares()) {
                Balance balance = balances.get(share.getUser().getId());
                if (balance != null) {
                    balance.owed = balance.owed.add(share.getAmount());
                }
            }
        }

        List<MemberBalanceResponse> memberBalances = balances.values().stream()
                .map(balance -> balance.toResponse(fractionDigits))
                .toList();
        return new BudgetResponse(
                trip.getBaseCurrency(),
                memberBalances,
                expenses.stream().map(this::toResponse).toList(),
                calculateSettlements(balances, fractionDigits));
    }

    @Transactional
    public ExpenseResponse addExpense(UUID tripId, UUID userId, CreateExpenseRequest request) {
        Trip trip = requireTripMember(tripId, userId);
        if (request == null || request.description() == null || request.description().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Descrierea cheltuielii este obligatorie.");
        }
        if (request.description().trim().length() > 120) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Descrierea cheltuielii nu poate depăși 120 de caractere.");
        }
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Suma trebuie să fie mai mare decât zero.");
        }
        BigDecimal normalizedAmount = request.amount().stripTrailingZeros();
        if (normalizedAmount.scale() > 4 || normalizedAmount.precision() - normalizedAmount.scale() > 15) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Suma poate avea cel mult 4 zecimale și 15 cifre întregi.");
        }

        String currency = currencyConversionService.normalizeCurrency(request.currency());
        if (normalizedAmount.scale() > fractionDigits(currency)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Suma are mai multe zecimale decât permite moneda selectată.");
        }
        CurrencyConversionService.RateQuote quote =
                currencyConversionService.getRate(currency, trip.getBaseCurrency());
        BigDecimal exchangeRate = quote.rate().setScale(10, RoundingMode.HALF_UP);
        int fractionDigits = fractionDigits(trip.getBaseCurrency());
        BigDecimal baseAmount = request.amount().multiply(exchangeRate)
                .setScale(fractionDigits, RoundingMode.HALF_UP);
        if (baseAmount.signum() <= 0
                || baseAmount.precision() > 19
                || baseAmount.precision() - baseAmount.scale() > 15) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Suma convertită trebuie să fie mai mare decât zero și să se încadreze în limita permisă.");
        }
        if (exchangeRate.precision() > 19 || exchangeRate.precision() - exchangeRate.scale() > 9) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cursul valutar primit nu este valid.");
        }

        List<TripMember> members = tripMemberRepository.findAllByTrip_IdOrderByJoinedAtAsc(tripId);
        User payer = members.stream()
                .map(TripMember::getUser)
                .filter(member -> member.getId().equals(userId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Doar membrii excursiei pot adăuga cheltuieli."));
        if (members.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Excursia nu are membri pentru împărțirea sumei.");
        }

        TripExpense expense = new TripExpense(
                trip,
                payer,
                request.description().trim(),
                request.amount(),
                currency,
                baseAmount,
                exchangeRate,
                quote.date());
        addEqualShares(expense, members, baseAmount, fractionDigits);
        return toResponse(tripExpenseRepository.save(expense));
    }

    private Trip requireTripMember(UUID tripId, UUID userId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Excursia nu a fost găsită."));
        if (!tripMemberRepository.existsByTrip_IdAndUser_Id(tripId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Nu ești membru al acestei excursii.");
        }
        return trip;
    }

    private Map<UUID, Balance> initializeBalances(List<TripMember> members, int fractionDigits) {
        Map<UUID, Balance> balances = new LinkedHashMap<>();
        for (TripMember member : members) {
            User user = member.getUser();
            balances.put(user.getId(), new Balance(user, fractionDigits));
        }
        return balances;
    }

    private void addEqualShares(
            TripExpense expense,
            List<TripMember> members,
            BigDecimal total,
            int fractionDigits) {
        BigDecimal unit = BigDecimal.ONE.movePointLeft(fractionDigits);
        BigDecimal baseShare = total.divide(
                BigDecimal.valueOf(members.size()), fractionDigits, RoundingMode.DOWN);
        int remainingUnits = total.subtract(baseShare.multiply(BigDecimal.valueOf(members.size())))
                .divide(unit)
                .intValueExact();
        List<User> recipients = members.stream()
                .map(TripMember::getUser)
                .sorted(Comparator.comparing(user -> user.getId().toString()))
                .toList();

        for (int index = 0; index < recipients.size(); index++) {
            BigDecimal share = baseShare.add(index < remainingUnits ? unit : BigDecimal.ZERO);
            expense.addShare(recipients.get(index), share);
        }
    }

    private ExpenseResponse toResponse(TripExpense expense) {
        List<ExpenseShareResponse> shares = expense.getShares().stream()
                .map(share -> new ExpenseShareResponse(
                        share.getUser().getId(),
                        displayName(share.getUser()),
                        share.getAmount()))
                .toList();
        return new ExpenseResponse(
                expense.getId(),
                expense.getDescription(),
                expense.getAmount(),
                expense.getCurrency(),
                expense.getBaseAmount(),
                expense.getExchangeRate(),
                expense.getExchangeRateDate(),
                expense.getCreatedAt(),
                expense.getPaidBy().getId(),
                displayName(expense.getPaidBy()),
                shares);
    }

    private List<SettlementResponse> calculateSettlements(Map<UUID, Balance> balances, int fractionDigits) {
        List<Balance> debtors = new ArrayList<>();
        List<Balance> creditors = new ArrayList<>();
        for (Balance balance : balances.values()) {
            BigDecimal net = balance.paid.subtract(balance.owed)
                    .setScale(fractionDigits, RoundingMode.HALF_UP);
            balance.net = net;
            if (net.signum() < 0) debtors.add(balance);
            if (net.signum() > 0) creditors.add(balance);
        }

        debtors.sort(Comparator.comparing(balance -> balance.net));
        creditors.sort(Comparator.comparing((Balance balance) -> balance.net).reversed());
        List<SettlementResponse> settlements = new ArrayList<>();
        int debtorIndex = 0;
        int creditorIndex = 0;
        while (debtorIndex < debtors.size() && creditorIndex < creditors.size()) {
            Balance debtor = debtors.get(debtorIndex);
            Balance creditor = creditors.get(creditorIndex);
            BigDecimal amount = debtor.net.abs().min(creditor.net)
                    .setScale(fractionDigits, RoundingMode.HALF_UP);
            if (amount.signum() > 0) {
                settlements.add(new SettlementResponse(
                        debtor.user.getId(),
                        displayName(debtor.user),
                        creditor.user.getId(),
                        displayName(creditor.user),
                        amount));
            }
            debtor.net = debtor.net.add(amount);
            creditor.net = creditor.net.subtract(amount);
            if (debtor.net.signum() == 0) debtorIndex++;
            if (creditor.net.signum() == 0) creditorIndex++;
        }
        return settlements;
    }

    private String displayName(User user) {
        return user.getFullName() == null || user.getFullName().isBlank()
                ? user.getEmail()
                : user.getFullName();
    }

    private int fractionDigits(String currency) {
        return Currency.getInstance(currency).getDefaultFractionDigits();
    }

    private static final class Balance {
        private final User user;
        private BigDecimal paid;
        private BigDecimal owed;
        private BigDecimal net;

        private Balance(User user, int fractionDigits) {
            this.user = user;
            this.paid = BigDecimal.ZERO.setScale(fractionDigits);
            this.owed = BigDecimal.ZERO.setScale(fractionDigits);
            this.net = BigDecimal.ZERO.setScale(fractionDigits);
        }

        private MemberBalanceResponse toResponse(int fractionDigits) {
            return new MemberBalanceResponse(
                    user.getId(),
                    user.getFullName() == null || user.getFullName().isBlank() ? user.getEmail() : user.getFullName(),
                    paid.setScale(fractionDigits, RoundingMode.HALF_UP),
                    owed.setScale(fractionDigits, RoundingMode.HALF_UP),
                    paid.subtract(owed).setScale(fractionDigits, RoundingMode.HALF_UP));
        }
    }
}
