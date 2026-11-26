package com.billwise.web.controller;

import com.billwise.service.BalanceService;
import com.billwise.web.dto.balance.BalanceResponse;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/groups")
public class BalanceRestController {

    private final BalanceService balanceService;

    public BalanceRestController(
            BalanceService balanceService) {
        this.balanceService = balanceService;
    }

    @GetMapping("/{groupId}/balances")
    public List<BalanceResponse> findBalances(
            @PathVariable Long groupId,
            Authentication authentication) {

        return balanceService.calculateBalances(
                groupId,
                authentication.getName());
    }
}