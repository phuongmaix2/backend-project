package com.billwise.web.dto.expense;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class ExpenseRequestValidationTests {

    private final Validator validator = Validation
            .buildDefaultValidatorFactory()
            .getValidator();

    @Test
    void rejectsAmountWithMoreThanTwoDecimalPlaces() {
        ExpenseRequest request = new ExpenseRequest();
        request.setAmount(new BigDecimal("12.345"));

        assertThat(validator.validateProperty(request, "amount"))
                .extracting(violation -> violation.getMessage())
                .containsExactly(
                        "Amount must have at most two decimal places");
    }

    @Test
    void acceptsAmountWithTwoDecimalPlaces() {
        ExpenseRequest request = new ExpenseRequest();
        request.setAmount(new BigDecimal("12.34"));

        assertThat(validator.validateProperty(request, "amount"))
                .isEmpty();
    }
}
