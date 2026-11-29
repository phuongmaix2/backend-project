package com.billwise.service;

import com.billwise.domain.Expense;
import com.billwise.domain.ExpenseCategory;
import com.billwise.domain.ExpenseGroup;
import com.billwise.domain.User;
import com.billwise.domain.SplitMethod;
import com.billwise.repository.ExpenseGroupRepository;
import com.billwise.repository.ExpenseRepository;
import com.billwise.repository.ExpenseShareRepository;
import com.billwise.repository.GroupMemberRepository;
import com.billwise.repository.UserRepository;
import com.billwise.web.dto.expense.ExpenseRequest;
import com.billwise.exception.ForbiddenOperationException;
import com.billwise.exception.ResourceNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.billwise.domain.ExpenseShare;

import java.util.List;

import org.mockito.ArgumentCaptor;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTests {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ExpenseGroupRepository groupRepository;

    @Mock
    private GroupMemberRepository memberRepository;

    @InjectMocks
    private ExpenseService expenseService;

    @Mock
    private ExpenseShareRepository expenseShareRepository;

    @Test
    void createsPersonalExpense() {
        User user = new User(
                "alice",
                "alice@example.com",
                "encoded-password");

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(user));

        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExpenseRequest request = new ExpenseRequest();

        request.setDescription("Lunch");
        request.setAmount(new BigDecimal("25.50"));
        request.setCurrency("EUR");
        request.setExpenseDate(LocalDate.of(2026, 11, 15));
        request.setCategory(ExpenseCategory.FOOD);

        var response = expenseService.createExpense(
                "alice",
                request);

        assertThat(response.description())
                .isEqualTo("Lunch");

        assertThat(response.amount())
                .isEqualByComparingTo("25.50");

        assertThat(response.currency())
                .isEqualTo("EUR");

        assertThat(response.groupId())
                .isNull();

        assertThat(response.creatorUsername())
                .isEqualTo("alice");

        assertThat(response.payerUsername())
                .isEqualTo("alice");
    }

    @Test
    void createsGroupExpenseForGroupMember() {
        User user = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);

        when(user.getId()).thenReturn(1L);
        when(user.getUsername()).thenReturn("alice");

        when(group.getId()).thenReturn(10L);
        when(group.getBaseCurrency()).thenReturn("EUR");

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(user));

        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));

        when(memberRepository.existsByGroupIdAndUserId(
                10L,
                1L)).thenReturn(true);

        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExpenseRequest request = new ExpenseRequest();

        request.setGroupId(10L);

        request.setParticipantUsernamesOrEmails(
                List.of("alice"));

        request.setDescription("Dinner");
        request.setAmount(new BigDecimal("60.00"));
        request.setCurrency("EUR");
        request.setExpenseDate(
                LocalDate.of(2026, 11, 15));
        request.setCategory(ExpenseCategory.FOOD);

        var response = expenseService.createExpense(
                "alice",
                request);

        assertThat(response.groupId())
                .isEqualTo(10L);

        assertThat(response.description())
                .isEqualTo("Dinner");

        assertThat(response.amount())
                .isEqualByComparingTo("60.00");

        assertThat(response.payerUsername())
                .isEqualTo("alice");
    }

    @Test
    void rejectsGroupExpenseForNonMember() {
        User user = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);

        when(user.getId()).thenReturn(1L);
        when(group.getId()).thenReturn(10L);

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(user));

        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));

        when(memberRepository.existsByGroupIdAndUserId(
                10L,
                1L)).thenReturn(false);

        ExpenseRequest request = new ExpenseRequest();
        request.setGroupId(10L);

        assertThatThrownBy(() -> expenseService.createExpense(
                "alice",
                request))
                .isInstanceOf(
                        ForbiddenOperationException.class)
                .hasMessage(
                        "You are not a member of this group");
    }

    @Test
    void rejectsExpenseCurrencyDifferentFromGroupCurrency() {
        User user = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);

        when(user.getId()).thenReturn(1L);
        when(group.getId()).thenReturn(10L);
        when(group.getBaseCurrency()).thenReturn("EUR");

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(user));

        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));

        when(memberRepository.existsByGroupIdAndUserId(
                10L,
                1L))
                .thenReturn(true);

        ExpenseRequest request = new ExpenseRequest();
        request.setGroupId(10L);
        request.setCurrency("USD");

        assertThatThrownBy(() -> expenseService.createExpense(
                "alice",
                request))
                .isInstanceOf(
                        com.billwise.exception.BusinessRuleException.class)
                .hasMessage(
                        "Expense currency must match the group currency");
    }

    @Test
    void returnsGroupExpenseDetailsWithSharesSortedByUsername() {
        User alice = mock(User.class);
        User bob = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);
        Expense expense = mock(Expense.class);
        ExpenseShare aliceShare = mock(ExpenseShare.class);
        ExpenseShare bobShare = mock(ExpenseShare.class);

        when(alice.getId()).thenReturn(1L);
        when(alice.getUsername()).thenReturn("alice");
        when(bob.getUsername()).thenReturn("bob");
        when(group.getId()).thenReturn(10L);
        when(expense.getId()).thenReturn(100L);
        when(expense.getGroup()).thenReturn(group);
        when(expense.getCreator()).thenReturn(alice);
        when(expense.getPayer()).thenReturn(alice);
        when(expense.getDescription()).thenReturn("Dinner");
        when(expense.getAmount()).thenReturn(new BigDecimal("30.00"));
        when(expense.getCurrency()).thenReturn("EUR");
        when(expense.getExpenseDate()).thenReturn(LocalDate.of(2026, 11, 29));
        when(expense.getCategory()).thenReturn(ExpenseCategory.FOOD);
        when(aliceShare.getParticipant()).thenReturn(alice);
        when(aliceShare.getShareAmount()).thenReturn(new BigDecimal("10.00"));
        when(bobShare.getParticipant()).thenReturn(bob);
        when(bobShare.getShareAmount()).thenReturn(new BigDecimal("20.00"));

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(alice));
        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));
        when(memberRepository.existsByGroupIdAndUserId(10L, 1L))
                .thenReturn(true);
        when(expenseRepository.findById(100L))
                .thenReturn(Optional.of(expense));
        when(expenseShareRepository.findByExpenseId(100L))
                .thenReturn(List.of(bobShare, aliceShare));

        var response = expenseService.findGroupExpenseDetails(
                10L,
                100L,
                "alice");

        assertThat(response.description()).isEqualTo("Dinner");
        assertThat(response.canEdit()).isTrue();
        assertThat(response.shares())
                .extracting(share -> share.participantUsername())
                .containsExactly("alice", "bob");
        assertThat(response.shares())
                .extracting(share -> share.shareAmount())
                .containsExactly(
                        new BigDecimal("10.00"),
                        new BigDecimal("20.00"));
    }

    @Test
    void rejectsExpenseDetailsFromAnotherGroup() {
        User alice = mock(User.class);
        ExpenseGroup requestedGroup = mock(ExpenseGroup.class);
        ExpenseGroup otherGroup = mock(ExpenseGroup.class);
        Expense expense = mock(Expense.class);

        when(alice.getId()).thenReturn(1L);
        when(otherGroup.getId()).thenReturn(20L);
        when(expense.getGroup()).thenReturn(otherGroup);
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(alice));
        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(requestedGroup));
        when(memberRepository.existsByGroupIdAndUserId(10L, 1L))
                .thenReturn(true);
        when(expenseRepository.findById(100L))
                .thenReturn(Optional.of(expense));

        assertThatThrownBy(() -> expenseService.findGroupExpenseDetails(
                10L,
                100L,
                "alice"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Expense not found in this group");
    }

    @Test
    void splitsAmountEquallyAndAssignsRemainderCents() {
        User alice = mock(User.class);
        User bob = mock(User.class);
        User charlie = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);

        when(alice.getId()).thenReturn(1L);
        when(alice.getUsername()).thenReturn("alice");

        when(bob.getId()).thenReturn(2L);

        when(charlie.getId()).thenReturn(3L);

        when(group.getId()).thenReturn(10L);
        when(group.getBaseCurrency()).thenReturn("EUR");

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(alice));

        when(userRepository.findByUsername("bob"))
                .thenReturn(Optional.of(bob));

        when(userRepository.findByUsername("charlie"))
                .thenReturn(Optional.of(charlie));

        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));

        when(memberRepository.existsByGroupIdAndUserId(
                10L, 1L))
                .thenReturn(true);

        when(memberRepository.existsByGroupIdAndUserId(
                10L, 2L))
                .thenReturn(true);

        when(memberRepository.existsByGroupIdAndUserId(
                10L, 3L))
                .thenReturn(true);

        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExpenseRequest request = new ExpenseRequest();

        request.setGroupId(10L);
        request.setParticipantUsernamesOrEmails(
                List.of("alice", "bob", "charlie"));
        request.setDescription("Dinner");
        request.setAmount(new BigDecimal("10.00"));
        request.setCurrency("EUR");
        request.setExpenseDate(
                LocalDate.of(2026, 11, 15));
        request.setCategory(ExpenseCategory.FOOD);

        expenseService.createExpense(
                "alice",
                request);

        ArgumentCaptor<List<ExpenseShare>> captor = ArgumentCaptor.forClass(List.class);

        verify(expenseShareRepository)
                .saveAll(captor.capture());

        List<ExpenseShare> shares = captor.getValue();

        assertThat(shares).hasSize(3);

        assertThat(shares.get(0).getShareAmount())
                .isEqualByComparingTo("3.34");

        assertThat(shares.get(1).getShareAmount())
                .isEqualByComparingTo("3.33");

        assertThat(shares.get(2).getShareAmount())
                .isEqualByComparingTo("3.33");
    }

    private ExpenseRequest threeMemberRequest(
            String amount,
            SplitMethod method,
            java.util.Map<String, BigDecimal> splitValues) {

        User alice = mock(User.class);
        User bob = mock(User.class);
        User charlie = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);

        when(alice.getId()).thenReturn(1L);
        when(bob.getId()).thenReturn(2L);
        when(charlie.getId()).thenReturn(3L);
        when(group.getId()).thenReturn(10L);
        when(group.getBaseCurrency()).thenReturn("EUR");

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(alice));
        when(userRepository.findByUsername("bob"))
                .thenReturn(Optional.of(bob));
        when(userRepository.findByUsername("charlie"))
                .thenReturn(Optional.of(charlie));
        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));
        when(memberRepository.existsByGroupIdAndUserId(
                org.mockito.ArgumentMatchers.eq(10L),
                any(Long.class)))
                .thenReturn(true);
        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExpenseRequest request = new ExpenseRequest();

        request.setGroupId(10L);
        request.setParticipantUsernamesOrEmails(
                List.of("alice", "bob", "charlie"));
        request.setDescription("Dinner");
        request.setAmount(new BigDecimal(amount));
        request.setCurrency("EUR");
        request.setExpenseDate(LocalDate.of(2026, 11, 15));
        request.setCategory(ExpenseCategory.FOOD);
        request.setSplitMethod(method);
        request.setSplitValues(splitValues);

        return request;
    }

    private List<ExpenseShare> savedShares() {
        ArgumentCaptor<List<ExpenseShare>> captor = ArgumentCaptor.forClass(List.class);

        verify(expenseShareRepository).saveAll(captor.capture());

        return captor.getValue();
    }

    @Test
    void splitsExpenseByPercentage() {
        var request = threeMemberRequest(
                "100.00",
                SplitMethod.PERCENTAGE,
                java.util.Map.of(
                        "alice", new BigDecimal("50"),
                        "bob", new BigDecimal("30"),
                        "charlie", new BigDecimal("20")));

        expenseService.createExpense("alice", request);

        List<ExpenseShare> shares = savedShares();

        assertThat(shares.get(0).getShareAmount()).isEqualByComparingTo("50.00");
        assertThat(shares.get(1).getShareAmount()).isEqualByComparingTo("30.00");
        assertThat(shares.get(2).getShareAmount()).isEqualByComparingTo("20.00");
    }

    @Test
    void percentageRoundingGivesLeftoverCentsToLowestUserIds() {
        var request = threeMemberRequest(
                "10.00",
                SplitMethod.PERCENTAGE,
                java.util.Map.of(
                        "alice", new BigDecimal("33.33"),
                        "bob", new BigDecimal("33.33"),
                        "charlie", new BigDecimal("33.34")));

        expenseService.createExpense("alice", request);

        List<ExpenseShare> shares = savedShares();

        // Floors: 3.33, 3.33, 3.33 (9.99). The leftover cent goes to alice (id 1).
        assertThat(shares.get(0).getShareAmount()).isEqualByComparingTo("3.34");
        assertThat(shares.get(1).getShareAmount()).isEqualByComparingTo("3.33");
        assertThat(shares.get(2).getShareAmount()).isEqualByComparingTo("3.33");

        assertThat(shares.stream()
                .map(ExpenseShare::getShareAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("10.00");
    }

    @Test
    void rejectsPercentagesThatDoNotTotal100() {
        var request = threeMemberRequest(
                "100.00",
                SplitMethod.PERCENTAGE,
                java.util.Map.of(
                        "alice", new BigDecimal("50"),
                        "bob", new BigDecimal("30"),
                        "charlie", new BigDecimal("30")));

        assertThatThrownBy(() -> expenseService.createExpense("alice", request))
                .isInstanceOf(com.billwise.exception.BusinessRuleException.class)
                .hasMessageContaining("100");
    }

    @Test
    void rejectsNonPositivePercentage() {
        var request = threeMemberRequest(
                "100.00",
                SplitMethod.PERCENTAGE,
                java.util.Map.of(
                        "alice", new BigDecimal("50"),
                        "bob", BigDecimal.ZERO,
                        "charlie", new BigDecimal("50")));

        assertThatThrownBy(() -> expenseService.createExpense("alice", request))
                .isInstanceOf(com.billwise.exception.BusinessRuleException.class)
                .hasMessageContaining("greater than zero");
    }

    @Test
    void splitsExpenseByCustomAmounts() {
        var request = threeMemberRequest(
                "20.50",
                SplitMethod.CUSTOM,
                java.util.Map.of(
                        "alice", new BigDecimal("10.00"),
                        "bob", new BigDecimal("7.25"),
                        "charlie", new BigDecimal("3.25")));

        expenseService.createExpense("alice", request);

        List<ExpenseShare> shares = savedShares();

        assertThat(shares.get(0).getShareAmount()).isEqualByComparingTo("10.00");
        assertThat(shares.get(1).getShareAmount()).isEqualByComparingTo("7.25");
        assertThat(shares.get(2).getShareAmount()).isEqualByComparingTo("3.25");
    }

    @Test
    void rejectsCustomAmountsThatDoNotTotalTheExpense() {
        var request = threeMemberRequest(
                "20.50",
                SplitMethod.CUSTOM,
                java.util.Map.of(
                        "alice", new BigDecimal("10.00"),
                        "bob", new BigDecimal("7.25"),
                        "charlie", new BigDecimal("3.00")));

        assertThatThrownBy(() -> expenseService.createExpense("alice", request))
                .isInstanceOf(com.billwise.exception.BusinessRuleException.class)
                .hasMessageContaining("total");
    }

    @Test
    void rejectsCustomAmountWithMoreThanTwoDecimalPlaces() {
        var request = threeMemberRequest(
                "20.50",
                SplitMethod.CUSTOM,
                java.util.Map.of(
                        "alice", new BigDecimal("10.001"),
                        "bob", new BigDecimal("7.249"),
                        "charlie", new BigDecimal("3.250")));

        assertThatThrownBy(() -> expenseService.createExpense("alice", request))
                .isInstanceOf(com.billwise.exception.BusinessRuleException.class)
                .hasMessageContaining("at most two decimals");
    }

    @Test
    void rejectsSplitValuesMissingAParticipant() {
        var request = threeMemberRequest(
                "20.00",
                SplitMethod.CUSTOM,
                java.util.Map.of(
                        "alice", new BigDecimal("10.00"),
                        "bob", new BigDecimal("10.00")));

        assertThatThrownBy(() -> expenseService.createExpense("alice", request))
                .isInstanceOf(com.billwise.exception.BusinessRuleException.class);
    }

    @Test
    void rejectsSplitValueForNonParticipant() {
        var request = threeMemberRequest(
                "20.00",
                SplitMethod.CUSTOM,
                java.util.Map.of(
                        "alice", new BigDecimal("10.00"),
                        "bob", new BigDecimal("5.00"),
                        "charlie", new BigDecimal("5.00"),
                        "david", new BigDecimal("1.00")));

        assertThatThrownBy(() -> expenseService.createExpense("alice", request))
                .isInstanceOf(com.billwise.exception.BusinessRuleException.class)
                .hasMessageContaining("only for participants");
    }

    @Test
    void rejectsSplittingAPersonalExpense() {
        User user = mock(User.class);

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(user));

        ExpenseRequest request = new ExpenseRequest();

        request.setDescription("Lunch");
        request.setAmount(new BigDecimal("10.00"));
        request.setCurrency("EUR");
        request.setExpenseDate(LocalDate.of(2026, 11, 15));
        request.setCategory(ExpenseCategory.FOOD);
        request.setSplitMethod(SplitMethod.PERCENTAGE);

        assertThatThrownBy(() -> expenseService.createExpense("alice", request))
                .isInstanceOf(com.billwise.exception.BusinessRuleException.class);
    }

    @Test
    void allowsExpenseCreatorToEditAndRebuildShares() {
        User alice = mock(User.class);
        User bob = mock(User.class);
        User owner = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);

        when(alice.getId()).thenReturn(1L);
        when(alice.getUsername()).thenReturn("alice");
        when(bob.getId()).thenReturn(2L);
        when(bob.getUsername()).thenReturn("bob");
        when(owner.getId()).thenReturn(3L);
        when(group.getId()).thenReturn(10L);
        when(group.getOwner()).thenReturn(owner);
        when(group.getBaseCurrency()).thenReturn("EUR");

        Expense expense = new Expense(
                group,
                alice,
                alice,
                "Old dinner",
                new BigDecimal("10.00"),
                "EUR",
                LocalDate.of(2026, 11, 28),
                ExpenseCategory.FOOD);

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(alice));
        when(userRepository.findByUsername("bob"))
                .thenReturn(Optional.of(bob));
        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));
        when(memberRepository.existsByGroupIdAndUserId(
                org.mockito.ArgumentMatchers.eq(10L),
                any(Long.class)))
                .thenReturn(true);
        when(expenseRepository.findById(100L))
                .thenReturn(Optional.of(expense));
        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExpenseRequest request = new ExpenseRequest();
        request.setGroupId(10L);
        request.setPayerUsernameOrEmail("bob");
        request.setParticipantUsernamesOrEmails(
                List.of("alice", "bob"));
        request.setDescription("Updated dinner");
        request.setAmount(new BigDecimal("20.00"));
        request.setCurrency("EUR");
        request.setExpenseDate(LocalDate.of(2026, 11, 29));
        request.setCategory(ExpenseCategory.FOOD);
        request.setSplitMethod(SplitMethod.EQUAL);

        var response = expenseService.updateGroupExpense(
                10L,
                100L,
                "alice",
                request);

        assertThat(response.description()).isEqualTo("Updated dinner");
        assertThat(response.amount()).isEqualByComparingTo("20.00");
        assertThat(response.payerUsername()).isEqualTo("bob");

        verify(expenseShareRepository).deleteByExpenseId(100L);
        verify(expenseShareRepository).flush();

        List<ExpenseShare> shares = savedShares();
        assertThat(shares).hasSize(2);
        assertThat(shares.get(0).getShareAmount())
                .isEqualByComparingTo("10.00");
        assertThat(shares.get(1).getShareAmount())
                .isEqualByComparingTo("10.00");
    }

    @Test
    void rejectsEditByMemberWhoIsNeitherCreatorNorOwner() {
        User creator = mock(User.class);
        User owner = mock(User.class);
        User member = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);
        Expense expense = mock(Expense.class);

        when(creator.getId()).thenReturn(1L);
        when(owner.getId()).thenReturn(2L);
        when(member.getId()).thenReturn(3L);
        when(group.getId()).thenReturn(10L);
        when(group.getOwner()).thenReturn(owner);
        when(expense.getGroup()).thenReturn(group);
        when(expense.getCreator()).thenReturn(creator);
        when(userRepository.findByUsername("charlie"))
                .thenReturn(Optional.of(member));
        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));
        when(memberRepository.existsByGroupIdAndUserId(10L, 3L))
                .thenReturn(true);
        when(expenseRepository.findById(100L))
                .thenReturn(Optional.of(expense));

        assertThatThrownBy(() -> expenseService.updateGroupExpense(
                10L,
                100L,
                "charlie",
                new ExpenseRequest()))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessage(
                        "Only the expense creator or group owner can edit this expense");
    }

    @Test
    void allowsExpenseCreatorToDeleteGroupExpense() {
        User creator = mock(User.class);
        User owner = mock(User.class);
        ExpenseGroup group = mock(ExpenseGroup.class);
        Expense expense = mock(Expense.class);

        when(creator.getId()).thenReturn(1L);
        when(owner.getId()).thenReturn(2L);
        when(group.getId()).thenReturn(10L);
        when(group.getOwner()).thenReturn(owner);

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(creator));

        when(groupRepository.findById(10L))
                .thenReturn(Optional.of(group));

        when(memberRepository.existsByGroupIdAndUserId(
                10L,
                1L))
                .thenReturn(true);

        when(expenseRepository.findById(20L))
                .thenReturn(Optional.of(expense));

        when(expense.getGroup())
                .thenReturn(group);

        when(expense.getCreator())
                .thenReturn(creator);

        expenseService.deleteGroupExpense(
                10L,
                20L,
                "alice");

        verify(expenseShareRepository)
                .deleteByExpenseId(20L);

        verify(expenseRepository)
                .delete(expense);
    }
}
