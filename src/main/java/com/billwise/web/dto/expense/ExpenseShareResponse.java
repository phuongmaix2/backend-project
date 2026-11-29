package com.billwise.web.dto.expense;

import com.billwise.domain.ExpenseShare;

import java.math.BigDecimal;

public record ExpenseShareResponse(
        String participantUsername,
        BigDecimal shareAmount) {

    public static ExpenseShareResponse from(ExpenseShare share) {
        return new ExpenseShareResponse(
                share.getParticipant().getUsername(),
                share.getShareAmount());
    }
}
