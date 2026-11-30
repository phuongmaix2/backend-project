package com.billwise.web.dto.expense;

import com.billwise.domain.Expense;
import com.billwise.domain.ExpenseCategory;
import com.billwise.domain.ExpenseShare;
import com.billwise.domain.SplitMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ExpenseDetailResponse(
        Long id,
        Long groupId,
        String creatorUsername,
        String payerUsername,
        String description,
        BigDecimal amount,
        String currency,
        LocalDate expenseDate,
        ExpenseCategory category,
        SplitMethod splitMethod,
        LocalDateTime createdAt,
        boolean canEdit,
        List<ExpenseShareResponse> shares) {

    public static ExpenseDetailResponse from(
            Expense expense,
            List<ExpenseShare> shares,
            boolean canEdit) {

        return new ExpenseDetailResponse(
                expense.getId(),
                expense.getGroup().getId(),
                expense.getCreator().getUsername(),
                expense.getPayer().getUsername(),
                expense.getDescription(),
                expense.getAmount(),
                expense.getCurrency(),
                expense.getExpenseDate(),
                expense.getCategory(),
                expense.getSplitMethod(),
                expense.getCreatedAt(),
                canEdit,
                shares.stream()
                        .map(ExpenseShareResponse::from)
                        .toList());
    }
}
