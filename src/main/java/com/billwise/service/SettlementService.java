package com.billwise.service;

import com.billwise.domain.ExpenseGroup;
import com.billwise.domain.Settlement;
import com.billwise.domain.User;
import com.billwise.exception.BusinessRuleException;
import com.billwise.exception.ForbiddenOperationException;
import com.billwise.exception.ResourceNotFoundException;
import com.billwise.repository.ExpenseGroupRepository;
import com.billwise.repository.GroupMemberRepository;
import com.billwise.repository.SettlementRepository;
import com.billwise.repository.UserRepository;
import com.billwise.web.dto.balance.BalanceResponse;
import com.billwise.web.dto.settlement.SettlementRequest;
import com.billwise.web.dto.settlement.SettlementResponse;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final UserRepository userRepository;
    private final ExpenseGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final BalanceService balanceService;

    public SettlementService(
            SettlementRepository settlementRepository,
            UserRepository userRepository,
            ExpenseGroupRepository groupRepository,
            GroupMemberRepository memberRepository,
            BalanceService balanceService) {

        this.settlementRepository = settlementRepository;
        this.userRepository = userRepository;
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.balanceService = balanceService;
    }

    @Transactional
    public SettlementResponse createSettlement(
            Long groupId,
            String currentUsername,
            SettlementRequest request) {

        User currentUser = findUser(currentUsername);
        ExpenseGroup group = findGroup(groupId);

        requireMember(groupId, currentUser.getId());

        User payer = findUser(request.getPayerUsername());
        User payee = findUser(request.getPayeeUsername());

        requireMember(groupId, payer.getId());
        requireMember(groupId, payee.getId());

        if (Objects.equals(payer.getId(), payee.getId())) {
            throw new BusinessRuleException(
                    "Payer and payee must be different members");
        }

        boolean isParticipant = Objects.equals(
                currentUser.getId(), payer.getId())
                || Objects.equals(currentUser.getId(), payee.getId());

        boolean isOwner = Objects.equals(
                currentUser.getId(), group.getOwner().getId());

        if (!isParticipant && !isOwner) {
            throw new ForbiddenOperationException(
                    "Only the payer, payee, or group owner can record this settlement");
        }

        List<BalanceResponse> balances = balanceService.calculateBalances(
                groupId,
                currentUsername);

        BigDecimal payerBalance = findBalance(balances, payer.getId());
        BigDecimal payeeBalance = findBalance(balances, payee.getId());

        if (payerBalance.signum() >= 0 || payeeBalance.signum() <= 0) {
            throw new BusinessRuleException(
                    "There is no outstanding debt between these members");
        }

        BigDecimal maximumSettlement = payerBalance
                .negate()
                .min(payeeBalance);

        if (request.getAmount().compareTo(maximumSettlement) > 0) {
            throw new BusinessRuleException(
                    "Settlement amount exceeds the outstanding debt");
        }

        Settlement settlement = new Settlement(
                group,
                payer,
                payee,
                currentUser,
                request.getAmount());

        return SettlementResponse.from(
                settlementRepository.save(settlement));
    }

    private BigDecimal findBalance(
            List<BalanceResponse> balances,
            Long userId) {

        return balances.stream()
                .filter(balance -> Objects.equals(
                        balance.userId(), userId))
                .map(BalanceResponse::balance)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Group member balance not found"));
    }

    private User findUser(String username) {
        String normalizedUsername = username
                .trim()
                .toLowerCase(Locale.ROOT);

        return userRepository
                .findByUsername(normalizedUsername)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found"));
    }

    private ExpenseGroup findGroup(Long groupId) {
        return groupRepository
                .findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Group not found"));
    }

    private void requireMember(Long groupId, Long userId) {
        if (!memberRepository.existsByGroupIdAndUserId(
                groupId,
                userId)) {

            throw new ForbiddenOperationException(
                    "You are not a member of this group");
        }
    }
}
