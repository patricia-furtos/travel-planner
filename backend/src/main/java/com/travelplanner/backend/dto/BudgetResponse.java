package com.travelplanner.backend.dto;

import java.util.List;

public record BudgetResponse(
        String baseCurrency,
        List<MemberBalanceResponse> balances,
        List<ExpenseResponse> expenses,
        List<SettlementResponse> settlements) {
}
