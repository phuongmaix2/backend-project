package com.billwise.service;

import com.billwise.domain.ExpenseGroup;
import com.billwise.domain.Settlement;
import com.billwise.domain.User;
import com.billwise.exception.BusinessRuleException;
import com.billwise.repository.ExpenseGroupRepository;
import com.billwise.repository.GroupMemberRepository;
import com.billwise.repository.SettlementRepository;
import com.billwise.repository.UserRepository;
import com.billwise.web.dto.balance.BalanceResponse;
import com.billwise.web.dto.settlement.SettlementRequest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SettlementServiceTests {

    @Mock
    private SettlementRepository settlementRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ExpenseGroupRepository groupRepository;

    @Mock
    private GroupMemberRepository memberRepository;

    @Mock
    private BalanceService balanceService;

    @InjectMocks
    private SettlementService settlementService;

    @Test
    void createsSettlementWithinOutstandingDebt() {
        User alice = mock(User.class);
        User bob = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);

        when(alice.getId()).thenReturn(1L);
        when(alice.getUsername()).thenReturn("alice");
        when(bob.getId()).thenReturn(2L);
        when(bob.getUsername()).thenReturn("bob");
        when(group.getId()).thenReturn(10L);
        when(group.getOwner()).thenReturn(alice);
        when(group.getBaseCurrency()).thenReturn("EUR");
        when(userRepository.findByUsername("bob"))
                .thenReturn(Optional.of(bob));
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(alice));
        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));
        when(memberRepository.existsByGroupIdAndUserId(
                org.mockito.ArgumentMatchers.eq(10L),
                anyLong()))
                .thenReturn(true);
        when(balanceService.calculateBalances(10L, "bob"))
                .thenReturn(List.of(
                        new BalanceResponse(1L, "alice", new BigDecimal("10.00")),
                        new BalanceResponse(2L, "bob", new BigDecimal("-10.00"))));
        when(settlementRepository.save(any(Settlement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SettlementRequest request = request(
                "bob",
                "alice",
                "10.00");

        var response = settlementService.createSettlement(
                10L,
                "bob",
                request);

        assertThat(response.payerUsername()).isEqualTo("bob");
        assertThat(response.payeeUsername()).isEqualTo("alice");
        assertThat(response.amount()).isEqualByComparingTo("10.00");
        assertThat(response.currency()).isEqualTo("EUR");
        verify(settlementRepository).save(any(Settlement.class));
    }

    @Test
    void rejectsSettlementAboveOutstandingDebt() {
        User alice = mock(User.class);
        User bob = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);

        when(alice.getId()).thenReturn(1L);
        when(bob.getId()).thenReturn(2L);
        when(group.getOwner()).thenReturn(alice);
        when(userRepository.findByUsername("bob"))
                .thenReturn(Optional.of(bob));
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(alice));
        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));
        when(memberRepository.existsByGroupIdAndUserId(
                org.mockito.ArgumentMatchers.eq(10L),
                anyLong()))
                .thenReturn(true);
        when(balanceService.calculateBalances(10L, "bob"))
                .thenReturn(List.of(
                        new BalanceResponse(1L, "alice", new BigDecimal("10.00")),
                        new BalanceResponse(2L, "bob", new BigDecimal("-10.00"))));

        SettlementRequest request = request(
                "bob",
                "alice",
                "10.01");

        assertThatThrownBy(() -> settlementService.createSettlement(
                10L,
                "bob",
                request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Settlement amount exceeds the outstanding debt");
    }

    private SettlementRequest request(
            String payerUsername,
            String payeeUsername,
            String amount) {

        SettlementRequest request = new SettlementRequest();
        request.setPayerUsername(payerUsername);
        request.setPayeeUsername(payeeUsername);
        request.setAmount(new BigDecimal(amount));
        return request;
    }
}
