package com.billwise.web.dto.settlement;

import com.billwise.domain.Settlement;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SettlementResponse(
        Long id,
        Long groupId,
        String payerUsername,
        String payeeUsername,
        BigDecimal amount,
        String currency,
        String createdByUsername,
        LocalDateTime createdAt) {

    public static SettlementResponse from(Settlement settlement) {
        return new SettlementResponse(
                settlement.getId(),
                settlement.getGroup().getId(),
                settlement.getPayer().getUsername(),
                settlement.getPayee().getUsername(),
                settlement.getAmount(),
                settlement.getGroup().getBaseCurrency(),
                settlement.getCreatedBy().getUsername(),
                settlement.getCreatedAt());
    }
}
