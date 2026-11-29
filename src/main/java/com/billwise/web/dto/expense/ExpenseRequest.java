package com.billwise.web.dto.expense;

import com.billwise.domain.ExpenseCategory;
import com.billwise.domain.SplitMethod;
import com.billwise.validation.ValidCurrency;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ExpenseRequest {

    private Long groupId;
    private String payerUsernameOrEmail;

    // Users who participate in splitting this expense.
    private List<String> participantUsernamesOrEmails = new ArrayList<>();

    // Defaults to EQUAL when omitted, so existing clients keep working.
    private SplitMethod splitMethod;

    // PERCENTAGE: participant -> percent. CUSTOM: participant -> amount.
    // Keys must match participantUsernamesOrEmails. Ignored for EQUAL.
    private Map<String, BigDecimal> splitValues = new HashMap<>();

    @NotBlank(message = "Description is required")
    @Size(max = 200, message = "Description must not exceed 200 characters")
    private String description;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Digits(
            integer = 17,
            fraction = 2,
            message = "Amount must have at most two decimal places")
    private BigDecimal amount;

    @NotBlank(message = "Currency is required")
    @ValidCurrency
    private String currency;

    @NotNull(message = "Expense date is required")
    private LocalDate expenseDate;

    @NotNull(message = "Category is required")
    private ExpenseCategory category;

    public SplitMethod getSplitMethod() {
        return splitMethod;
    }

    public void setSplitMethod(SplitMethod splitMethod) {
        this.splitMethod = splitMethod;
    }

    public Map<String, BigDecimal> getSplitValues() {
        return splitValues;
    }

    public void setSplitValues(Map<String, BigDecimal> splitValues) {
        this.splitValues = splitValues;
    }

    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }

    public String getPayerUsernameOrEmail() {
        return payerUsernameOrEmail;
    }

    public void setPayerUsernameOrEmail(
            String payerUsernameOrEmail) {
        this.payerUsernameOrEmail = payerUsernameOrEmail;
    }

    public String getDescription() {
        return description;
    }

    public List<String> getParticipantUsernamesOrEmails() {
        return participantUsernamesOrEmails;
    }

    public void setParticipantUsernamesOrEmails(
            List<String> participantUsernamesOrEmails) {

        this.participantUsernamesOrEmails = participantUsernamesOrEmails;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public void setExpenseDate(LocalDate expenseDate) {
        this.expenseDate = expenseDate;
    }

    public ExpenseCategory getCategory() {
        return category;
    }

    public void setCategory(ExpenseCategory category) {
        this.category = category;
    }

}
