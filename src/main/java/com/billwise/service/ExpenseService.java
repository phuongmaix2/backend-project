package com.billwise.service;

import com.billwise.domain.Expense;
import com.billwise.domain.ExpenseGroup;
import com.billwise.domain.User;
import com.billwise.exception.ForbiddenOperationException;
import com.billwise.exception.ResourceNotFoundException;
import com.billwise.repository.ExpenseGroupRepository;
import com.billwise.repository.ExpenseRepository;
import com.billwise.repository.GroupMemberRepository;
import com.billwise.repository.UserRepository;
import com.billwise.web.dto.expense.ExpenseRequest;
import com.billwise.web.dto.expense.ExpenseResponse;
import com.billwise.web.dto.expense.ExpenseDetailResponse;
import com.billwise.repository.ExpenseShareRepository;
import com.billwise.domain.ExpenseShare;
import com.billwise.exception.ConflictException;
import com.billwise.exception.BusinessRuleException;
import com.billwise.domain.SplitMethod;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Applies expense validation and creates
 * the immutable share records used by reports and balances.
 */
@Service
public class ExpenseService {

        private final ExpenseRepository expenseRepository;
        private final UserRepository userRepository;
        private final ExpenseGroupRepository groupRepository;
        private final GroupMemberRepository memberRepository;
        private final ExpenseShareRepository expenseShareRepository;

        public ExpenseService(
                        ExpenseRepository expenseRepository,
                        UserRepository userRepository,
                        ExpenseGroupRepository groupRepository,
                        GroupMemberRepository memberRepository,
                        ExpenseShareRepository expenseShareRepository) {
                {

                        this.expenseRepository = expenseRepository;
                        this.userRepository = userRepository;
                        this.groupRepository = groupRepository;
                        this.memberRepository = memberRepository;
                        this.expenseShareRepository = expenseShareRepository;
                }
        }

        /**
         * Creates a personal or group expense and
         * its participant shares atomically.
         */
        @Transactional
        public ExpenseResponse createExpense(
                        String currentUsername,
                        ExpenseRequest request) {

                User creator = findUser(currentUsername);

                SplitMethod splitMethod = request.getSplitMethod() == null
                                ? SplitMethod.EQUAL
                                : request.getSplitMethod();

                if (request.getGroupId() == null
                                && splitMethod != SplitMethod.EQUAL) {

                        throw new BusinessRuleException(
                                        "Personal expenses cannot be split");
                }

                ExpenseGroup group = null;

                if (request.getGroupId() != null) {
                        group = findGroup(request.getGroupId());

                        requireMember(group.getId(), creator.getId());
                        requireMatchingCurrency(
                                        group,
                                        request.getCurrency());
                }

                User payer = resolvePayer(
                                currentUsername,
                                request.getPayerUsernameOrEmail());

                if (group == null) {
                        if (!Objects.equals(
                                        payer.getId(),
                                        creator.getId())) {
                                throw new ForbiddenOperationException(
                                                "A personal expense can only belong to you");
                        }
                } else {
                        requireMember(
                                        group.getId(),
                                        payer.getId());
                }

                Expense expense = new Expense(
                                group,
                                creator,
                                payer,
                                request.getDescription(),
                                request.getAmount(),
                                request.getCurrency(),
                                request.getExpenseDate(),
                                request.getCategory());

                expense.setSplitMethod(splitMethod);

                Expense savedExpense = expenseRepository.save(expense);

                List<User> participants = resolveParticipants(
                                group,
                                creator,
                                request.getParticipantUsernamesOrEmails());

                expenseShareRepository.saveAll(
                                buildShares(
                                                savedExpense,
                                                splitMethod,
                                                participants,
                                                request.getParticipantUsernamesOrEmails(),
                                                request.getSplitValues()));

                return ExpenseResponse.from(savedExpense);
        }

        @Transactional(readOnly = true)
        public List<ExpenseResponse> findPersonalExpenses(
                        String currentUsername) {

                User user = findUser(currentUsername);

                return expenseRepository
                                .findByCreatorIdAndGroupIsNullOrderByExpenseDateDesc(
                                                user.getId())
                                .stream()
                                .map(ExpenseResponse::from)
                                .toList();
        }

        @Transactional(readOnly = true)
        public List<ExpenseResponse> findGroupExpenses(
                        Long groupId,
                        String currentUsername) {

                User user = findUser(currentUsername);

                findGroup(groupId);

                requireMember(groupId, user.getId());

                return expenseRepository
                                .findByGroupIdOrderByExpenseDateDescCreatedAtDescIdDesc(
                                                groupId)
                                .stream()
                                .map(ExpenseResponse::from)
                                .toList();
        }

        @Transactional(readOnly = true)
        public ExpenseDetailResponse findGroupExpenseDetails(
                        Long groupId,
                        Long expenseId,
                        String currentUsername) {

                User user = findUser(currentUsername);

                ExpenseGroup group = findGroup(groupId);
                requireMember(groupId, user.getId());

                Expense expense = expenseRepository
                                .findById(expenseId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Expense not found"));

                if (expense.getGroup() == null
                                || !Objects.equals(
                                                expense.getGroup().getId(),
                                                groupId)) {

                        throw new ResourceNotFoundException(
                                        "Expense not found in this group");
                }

                List<ExpenseShare> shares = expenseShareRepository
                                .findByExpenseId(expenseId)
                                .stream()
                                .sorted(Comparator.comparing(
                                                share -> share.getParticipant().getUsername(),
                                                String.CASE_INSENSITIVE_ORDER))
                                .toList();

                boolean canEdit = Objects.equals(
                                expense.getCreator().getId(),
                                user.getId())
                                || Objects.equals(
                                                group.getOwner().getId(),
                                                user.getId());

                return ExpenseDetailResponse.from(
                                expense,
                                shares,
                                canEdit);
        }

        @Transactional
        public ExpenseResponse updateGroupExpense(
                        Long groupId,
                        Long expenseId,
                        String currentUsername,
                        ExpenseRequest request) {

                User currentUser = findUser(currentUsername);
                ExpenseGroup group = findGroup(groupId);

                requireMember(groupId, currentUser.getId());

                Expense expense = expenseRepository
                                .findById(expenseId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Expense not found"));

                if (expense.getGroup() == null
                                || !Objects.equals(
                                                expense.getGroup().getId(),
                                                groupId)) {

                        throw new ResourceNotFoundException(
                                        "Expense not found in this group");
                }

                boolean isCreator = Objects.equals(
                                expense.getCreator().getId(),
                                currentUser.getId());

                boolean isOwner = Objects.equals(
                                group.getOwner().getId(),
                                currentUser.getId());

                if (!isCreator && !isOwner) {
                        throw new ForbiddenOperationException(
                                        "Only the expense creator or group owner can edit this expense");
                }

                requireMatchingCurrency(group, request.getCurrency());

                User payer = resolvePayer(
                                currentUsername,
                                request.getPayerUsernameOrEmail());

                requireMember(groupId, payer.getId());

                List<User> participants = resolveParticipants(
                                group,
                                currentUser,
                                request.getParticipantUsernamesOrEmails());

                SplitMethod splitMethod = request.getSplitMethod() == null
                                ? SplitMethod.EQUAL
                                : request.getSplitMethod();

                expense.setPayer(payer);
                expense.setDescription(request.getDescription());
                expense.setAmount(request.getAmount());
                expense.setCurrency(request.getCurrency());
                expense.setExpenseDate(request.getExpenseDate());
                expense.setCategory(request.getCategory());
                expense.setSplitMethod(splitMethod);

                List<ExpenseShare> shares = buildShares(
                                expense,
                                splitMethod,
                                participants,
                                request.getParticipantUsernamesOrEmails(),
                                request.getSplitValues());

                expenseShareRepository.deleteByExpenseId(expenseId);
                expenseShareRepository.flush();

                Expense savedExpense = expenseRepository.save(expense);
                expenseShareRepository.saveAll(shares);

                return ExpenseResponse.from(savedExpense);
        }

        @Transactional
        public void deleteGroupExpense(
                        Long groupId,
                        Long expenseId,
                        String currentUsername) {

                User currentUser = findUser(currentUsername);
                ExpenseGroup group = findGroup(groupId);

                requireMember(groupId, currentUser.getId());

                Expense expense = expenseRepository
                                .findById(expenseId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Expense not found"));

                if (expense.getGroup() == null
                                || !Objects.equals(
                                                expense.getGroup().getId(),
                                                groupId)) {

                        throw new ResourceNotFoundException(
                                        "Expense not found in this group");
                }

                boolean isCreator = Objects.equals(
                                expense.getCreator().getId(),
                                currentUser.getId());

                boolean isOwner = Objects.equals(
                                group.getOwner().getId(),
                                currentUser.getId());

                if (!isCreator && !isOwner) {
                        throw new ForbiddenOperationException(
                                        "Only the expense creator or group owner can delete this expense");
                }

                expenseShareRepository.deleteByExpenseId(expenseId);
                expenseRepository.delete(expense);
        }

        private List<User> resolveParticipants(
                        ExpenseGroup group,
                        User creator,
                        List<String> participantValues) {

                if (group == null) {
                        return new ArrayList<>(
                                        List.of(creator));
                }

                if (participantValues == null
                                || participantValues.isEmpty()) {

                        throw new ConflictException(
                                        "At least one participant is required");
                }

                List<User> participants = new ArrayList<>();
                Set<Long> participantIds = new HashSet<>();

                for (String participantValue : participantValues) {
                        User participant = findUserByUsernameOrEmail(
                                        participantValue);

                        requireMember(
                                        group.getId(),
                                        participant.getId());

                        if (!participantIds.add(participant.getId())) {
                                throw new ConflictException(
                                                "Duplicate participant");
                        }

                        participants.add(participant);
                }

                return participants;
        }

        /**
         * Builds shares for the chosen split method. Share amounts are stored
         * per participant, so the method itself does not need to be persisted.
         */
        private List<ExpenseShare> buildShares(
                        Expense expense,
                        SplitMethod method,
                        List<User> participants,
                        List<String> participantValues,
                        Map<String, BigDecimal> splitValues) {

                if (method == SplitMethod.EQUAL) {
                        return buildEqualShares(expense, participants);
                }

                // participants were resolved in the same order as participantValues.
                List<String> keys = participantValues.stream()
                                .map(this::normalizeKey)
                                .toList();

                Map<String, BigDecimal> values = new HashMap<>();

                if (splitValues != null) {
                        for (Map.Entry<String, BigDecimal> entry : splitValues.entrySet()) {
                                if (entry.getKey() == null
                                                || entry.getValue() == null
                                                || values.put(
                                                                normalizeKey(entry.getKey()),
                                                                entry.getValue()) != null) {

                                        throw new BusinessRuleException(
                                                        "Split values are invalid");
                                }
                        }
                }

                if (!values.keySet().equals(new HashSet<>(keys))) {
                        throw new BusinessRuleException(
                                        "Split values must be provided for every participant, and only for participants");
                }

                long totalCents = expense.getAmount()
                                .setScale(2, RoundingMode.HALF_UP)
                                .movePointRight(2)
                                .longValueExact();

                long[] cents = method == SplitMethod.PERCENTAGE
                                ? percentageCents(totalCents, keys, values, participants)
                                : customCents(totalCents, keys, values);

                List<ExpenseShare> shares = new ArrayList<>();

                for (int index = 0; index < participants.size(); index++) {
                        shares.add(new ExpenseShare(
                                        expense,
                                        participants.get(index),
                                        BigDecimal.valueOf(cents[index])
                                                        .movePointLeft(2)));
                }

                return shares;
        }

        /**
         * Percentages must total exactly 100. Each share is rounded down to the
         * cent; the leftover cents go to participants by ascending user id.
         */
        private long[] percentageCents(
                        long totalCents,
                        List<String> keys,
                        Map<String, BigDecimal> values,
                        List<User> participants) {

                BigDecimal percentTotal = BigDecimal.ZERO;
                long[] cents = new long[keys.size()];
                long assigned = 0;

                for (int index = 0; index < keys.size(); index++) {
                        BigDecimal percent = values.get(keys.get(index));

                        if (percent.signum() <= 0) {
                                throw new BusinessRuleException(
                                                "Each percentage must be greater than zero");
                        }

                        percentTotal = percentTotal.add(percent);

                        cents[index] = BigDecimal.valueOf(totalCents)
                                        .multiply(percent)
                                        .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                                        .longValueExact();

                        assigned += cents[index];
                }

                if (percentTotal.compareTo(BigDecimal.valueOf(100)) != 0) {
                        throw new BusinessRuleException(
                                        "Percentages must total exactly 100");
                }

                List<Integer> order = new ArrayList<>();

                for (int index = 0; index < participants.size(); index++) {
                        order.add(index);
                }

                order.sort(Comparator.comparing(
                                index -> participants.get(index).getId(),
                                Comparator.nullsLast(Comparator.naturalOrder())));

                long remaining = totalCents - assigned;

                for (int position = 0; position < remaining; position++) {
                        cents[order.get(position)]++;
                }

                return cents;
        }

        /** Custom amounts must have at most two decimals and total the expense. */
        private long[] customCents(
                        long totalCents,
                        List<String> keys,
                        Map<String, BigDecimal> values) {

                long[] cents = new long[keys.size()];
                long sum = 0;

                for (int index = 0; index < keys.size(); index++) {
                        BigDecimal amount = values.get(keys.get(index));

                        if (amount.signum() <= 0
                                        || amount.stripTrailingZeros().scale() > 2) {

                                throw new BusinessRuleException(
                                                "Each custom amount must be greater than zero with at most two decimals");
                        }

                        cents[index] = amount.movePointRight(2).longValueExact();
                        sum += cents[index];
                }

                if (sum != totalCents) {
                        throw new BusinessRuleException(
                                        "Custom amounts must total the expense amount");
                }

                return cents;
        }

        private String normalizeKey(String value) {
                return value.trim().toLowerCase(Locale.ROOT);
        }

        /**
         * Splits cents exactly. Any remainder is assigned by ascending user id,
         * making the result deterministic and ensuring shares equal the total.
         */
        private List<ExpenseShare> buildEqualShares(
                        Expense expense,
                        List<User> participants) {

                participants.sort(
                                Comparator.comparing(
                                                User::getId,
                                                Comparator.nullsLast(
                                                                Comparator.naturalOrder())));

                BigDecimal total = expense.getAmount()
                                .setScale(2, RoundingMode.HALF_UP);

                long totalCents = total.movePointRight(2)
                                .longValueExact();

                long baseCents = totalCents / participants.size();

                long remainingCents = totalCents % participants.size();

                List<ExpenseShare> shares = new ArrayList<>();

                for (int index = 0; index < participants.size(); index++) {

                        long participantCents = baseCents
                                        + (index < remainingCents ? 1 : 0);

                        BigDecimal shareAmount = BigDecimal.valueOf(participantCents)
                                        .movePointLeft(2);

                        shares.add(
                                        new ExpenseShare(
                                                        expense,
                                                        participants.get(index),
                                                        shareAmount));
                }

                return shares;
        }

        private User resolvePayer(
                        String currentUsername,
                        String payerUsernameOrEmail) {

                if (payerUsernameOrEmail == null
                                || payerUsernameOrEmail.isBlank()) {

                        return findUser(currentUsername);
                }

                return findUserByUsernameOrEmail(
                                payerUsernameOrEmail);
        }

        private void requireMember(
                        Long groupId,
                        Long userId) {

                boolean isMember = memberRepository.existsByGroupIdAndUserId(
                                groupId,
                                userId);

                if (!isMember) {
                        throw new ForbiddenOperationException(
                                        "You are not a member of this group");
                }
        }

        private void requireMatchingCurrency(
                        ExpenseGroup group,
                        String expenseCurrency) {

                if (expenseCurrency == null
                                || !group.getBaseCurrency().equalsIgnoreCase(
                                                expenseCurrency.trim())) {

                        throw new BusinessRuleException(
                                        "Expense currency must match the group currency");
                }
        }

        private User findUser(String username) {
                String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);

                return userRepository
                                .findByUsername(normalizedUsername)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "User not found"));
        }

        private User findUserByUsernameOrEmail(
                        String usernameOrEmail) {

                String normalizedValue = usernameOrEmail
                                .trim()
                                .toLowerCase(Locale.ROOT);

                if (normalizedValue.contains("@")) {
                        return userRepository
                                        .findByEmail(normalizedValue)
                                        .orElseThrow(() -> new ResourceNotFoundException(
                                                        "User not found"));
                }

                return findUser(normalizedValue);
        }

        private ExpenseGroup findGroup(Long groupId) {
                return groupRepository
                                .findById(groupId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Group not found"));
        }

}
