package com.billwise.web.controller;

import com.billwise.service.SettlementService;
import com.billwise.web.dto.settlement.SettlementRequest;
import com.billwise.web.dto.settlement.SettlementResponse;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/groups")
public class SettlementRestController {

    private final SettlementService settlementService;

    public SettlementRestController(
            SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @PostMapping("/{groupId}/settlements")
    @ResponseStatus(HttpStatus.CREATED)
    public SettlementResponse createSettlement(
            @PathVariable Long groupId,
            @Valid @RequestBody SettlementRequest request,
            Authentication authentication) {

        return settlementService.createSettlement(
                groupId,
                authentication.getName(),
                request);
    }
}
