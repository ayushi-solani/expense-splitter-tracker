package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.CreateExpenseRequest;
import com.ayushi.expensetracker.dto.ExpenseResponse;
import com.ayushi.expensetracker.dto.ItemRequest;
import com.ayushi.expensetracker.dto.SplitResponse;
import com.ayushi.expensetracker.dto.SplitType;
import com.ayushi.expensetracker.entity.Expense;
import com.ayushi.expensetracker.entity.ExpenseSplit;
import com.ayushi.expensetracker.entity.Group;
import com.ayushi.expensetracker.entity.User;
import com.ayushi.expensetracker.repository.ExpenseRepository;
import com.ayushi.expensetracker.repository.GroupRepository;
import com.ayushi.expensetracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final ExchangeRateService exchangeRateService;

    public ExpenseService(ExpenseRepository expenseRepository,
                          GroupRepository groupRepository,
                          UserRepository userRepository,
                          ExchangeRateService exchangeRateService) {
        this.expenseRepository = expenseRepository;
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.exchangeRateService = exchangeRateService;
    }

    @Transactional
    public ExpenseResponse createExpense(CreateExpenseRequest request, String email) {
        User payer = findUser(email);

        Expense expense = new Expense();
        expense.setPaidBy(payer);
        populate(expense, request, payer);

        return toResponse(expenseRepository.save(expense));
    }

    /** Replaces everything about an expense. Only the person who paid can do this. */
    @Transactional
    public ExpenseResponse updateExpense(Long expenseId, CreateExpenseRequest request, String email) {
        User user = findUser(email);
        Expense expense = findExpense(expenseId);
        requireCanModify(expense, user);

        // Any validation failure below rolls the whole change back, so nothing is half-edited
        expense.getSplits().clear();
        populate(expense, request, user);

        return toResponse(expenseRepository.save(expense));
    }

    @Transactional
    public void deleteExpense(Long expenseId, String email) {
        User user = findUser(email);
        Expense expense = findExpense(expenseId);
        requireCanModify(expense, user);

        expenseRepository.delete(expense);
    }

    @Transactional(readOnly = true)
    public ExpenseResponse getExpense(Long expenseId, String email) {
        User user = findUser(email);
        Expense expense = findExpense(expenseId);

        if (expense.getGroup() != null) {
            requireMember(expense.getGroup(), user);
        } else if (!expense.getPaidBy().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Expense not found");
        }
        return toResponse(expense);
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> getMyExpenses(String email) {
        User user = findUser(email);
        return expenseRepository.findByPaidByIdOrderByExpenseDateDesc(user.getId()).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> getGroupExpenses(Long groupId, String email) {
        User user = findUser(email);
        Group group = findGroup(groupId);
        requireMember(group, user);

        return expenseRepository.findByGroupId(groupId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    /** Fills an expense (new or existing, with its splits already cleared) from a request. */
    private void populate(Expense expense, CreateExpenseRequest request, User payer) {
        expense.setDescription(request.getDescription());
        expense.setCategory(request.getCategory());
        expense.setExpenseDate(request.getExpenseDate());

        // Personal expense: no group, no splits, no conversion
        if (request.getGroupId() == null) {
            String currency = currencyOrDefault(request.getCurrency(), "INR");
            BigDecimal amount = requireAmount(request);
            expense.setGroup(null);
            expense.setCurrency(currency);
            expense.setAmount(amount);
            expense.setOriginalCurrency(currency);
            expense.setOriginalAmount(amount);
            expense.setExchangeRate(BigDecimal.ONE);
            return;
        }

        Group group = findGroup(request.getGroupId());
        requireMember(group, payer);
        expense.setGroup(group);

        String groupCurrency = group.getDefaultCurrency().toUpperCase();
        String paidCurrency = currencyOrDefault(request.getCurrency(), groupCurrency);

        // Sorted by id so "all members" splits are deterministic
        List<User> members = group.getMembers().stream()
                .sorted(Comparator.comparing(User::getId))
                .collect(Collectors.toList());
        Map<String, User> membersByEmail = new LinkedHashMap<>();
        Map<Long, User> membersById = new LinkedHashMap<>();
        for (User m : members) {
            membersByEmail.put(m.getEmail(), m);
            membersById.put(m.getId(), m);
        }

        // The split is worked out in the currency that was paid
        SplitType type = request.getSplitType() == null ? SplitType.EQUAL : request.getSplitType();
        List<SplitCalculator.ShareLine> lines;
        BigDecimal originalTotal;

        if (type == SplitType.EQUAL) {
            originalTotal = requireAmount(request);
            List<Long> participantIds = resolveParticipants(request.getSplitAmongEmails(), membersByEmail);
            lines = SplitCalculator.splitEqually(originalTotal, participantIds).entrySet().stream()
                    .map(e -> new SplitCalculator.ShareLine(e.getKey(), e.getValue(), null))
                    .collect(Collectors.toList());
        } else {
            if (request.getItems() == null || request.getItems().isEmpty()) {
                throw new IllegalArgumentException("An itemized split needs at least one item");
            }

            BigDecimal extra = request.getExtraCharges() == null
                    ? BigDecimal.ZERO : money(request.getExtraCharges());
            if (extra.signum() < 0) {
                throw new IllegalArgumentException("Extra charges cannot be negative");
            }

            List<SplitCalculator.Item> items = new ArrayList<>();
            BigDecimal itemsTotal = BigDecimal.ZERO;
            for (ItemRequest item : request.getItems()) {
                if (item.amount() == null || item.amount().signum() <= 0) {
                    throw new IllegalArgumentException("Each item needs a positive amount");
                }
                BigDecimal itemAmount = money(item.amount());
                List<Long> ids = resolveParticipants(item.participantEmails(), membersByEmail);
                items.add(new SplitCalculator.Item(item.label(), itemAmount, ids));
                itemsTotal = itemsTotal.add(itemAmount);
            }

            originalTotal = itemsTotal.add(extra);
            if (request.getAmount() != null && money(request.getAmount()).compareTo(originalTotal) != 0) {
                throw new IllegalArgumentException("Amount " + money(request.getAmount())
                        + " does not match items plus extra charges (" + originalTotal + ")");
            }
            lines = SplitCalculator.splitItemized(items, extra);
        }

        // Convert to the group's currency. Shares are rescaled so they still add up exactly.
        BigDecimal rate = exchangeRateService.resolveRate(
                paidCurrency, groupCurrency, request.getExpenseDate(), request.getExchangeRate());
        BigDecimal groupTotal = originalTotal;
        if (!paidCurrency.equals(groupCurrency)) {
            groupTotal = originalTotal.multiply(rate).setScale(2, RoundingMode.HALF_UP);
            if (groupTotal.signum() <= 0) {
                throw new IllegalArgumentException("The converted amount is too small");
            }
            lines = SplitCalculator.rescale(lines, groupTotal);
        }

        expense.setOriginalAmount(originalTotal);
        expense.setOriginalCurrency(paidCurrency);
        expense.setExchangeRate(rate);
        expense.setAmount(groupTotal);
        expense.setCurrency(groupCurrency);

        for (SplitCalculator.ShareLine line : lines) {
            ExpenseSplit split = new ExpenseSplit();
            split.setExpense(expense);
            split.setUser(membersById.get(line.userId()));
            split.setShareAmount(line.amount());
            split.setItemLabel(line.itemLabel());
            expense.getSplits().add(split);
        }
    }

    /** Only the payer can change an expense, and not once someone in it has left the group. */
    private void requireCanModify(Expense expense, User user) {
        if (!expense.getPaidBy().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Only the person who paid can change this expense");
        }

        Group group = expense.getGroup();
        if (group == null) {
            return;
        }
        requireMember(group, user);

        Set<Long> memberIds = new HashSet<>();
        for (User m : group.getMembers()) {
            memberIds.add(m.getId());
        }
        for (ExpenseSplit split : expense.getSplits()) {
            if (!memberIds.contains(split.getUser().getId())) {
                throw new IllegalArgumentException(
                        "This expense involves someone who has left the group, so it can no longer be changed");
            }
        }
    }

    private List<Long> resolveParticipants(List<String> emails, Map<String, User> membersByEmail) {
        if (emails == null || emails.isEmpty()) {
            return membersByEmail.values().stream().map(User::getId).collect(Collectors.toList());
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (String participantEmail : emails) {
            User member = membersByEmail.get(participantEmail);
            if (member == null) {
                throw new IllegalArgumentException(participantEmail + " is not a member of this group");
            }
            ids.add(member.getId());
        }
        return new ArrayList<>(ids);
    }

    private BigDecimal requireAmount(CreateExpenseRequest request) {
        if (request.getAmount() == null || request.getAmount().signum() <= 0) {
            throw new IllegalArgumentException("Amount is required and must be positive");
        }
        return money(request.getAmount());
    }

    private BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private String currencyOrDefault(String currency, String fallback) {
        return (currency == null || currency.isBlank()) ? fallback.toUpperCase() : currency.trim().toUpperCase();
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private Group findGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("Group not found"));
    }

    private Expense findExpense(Long expenseId) {
        return expenseRepository.findById(expenseId)
                .orElseThrow(() -> new IllegalArgumentException("Expense not found"));
    }

    private void requireMember(Group group, User user) {
        boolean isMember = group.getMembers().stream()
                .anyMatch(m -> m.getId().equals(user.getId()));
        if (!isMember) {
            throw new IllegalArgumentException("You are not a member of this group");
        }
    }

    private ExpenseResponse toResponse(Expense e) {
        List<SplitResponse> splits = e.getSplits().stream()
                .map(s -> new SplitResponse(s.getUser().getEmail(), s.getShareAmount(), s.getItemLabel()))
                .collect(Collectors.toList());

        // Rows saved before multi-currency have no original values: fall back to the stored amount
        BigDecimal originalAmount = e.getOriginalAmount() != null ? e.getOriginalAmount() : e.getAmount();
        String originalCurrency = e.getOriginalCurrency() != null ? e.getOriginalCurrency() : e.getCurrency();
        BigDecimal rate = e.getExchangeRate() != null ? e.getExchangeRate() : BigDecimal.ONE;

        return new ExpenseResponse(
                e.getId(),
                e.getGroup() != null ? e.getGroup().getId() : null,
                e.getPaidBy().getEmail(),
                e.getDescription(),
                e.getAmount(),
                e.getCurrency(),
                originalAmount,
                originalCurrency,
                rate,
                e.getCategory(),
                e.getExpenseDate(),
                splits
        );
    }
}