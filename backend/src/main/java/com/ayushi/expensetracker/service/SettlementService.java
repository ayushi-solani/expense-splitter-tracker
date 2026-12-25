package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.CreateSettlementRequest;
import com.ayushi.expensetracker.dto.SettlementResponse;
import com.ayushi.expensetracker.entity.Group;
import com.ayushi.expensetracker.entity.Settlement;
import com.ayushi.expensetracker.entity.User;
import com.ayushi.expensetracker.repository.GroupRepository;
import com.ayushi.expensetracker.repository.SettlementRepository;
import com.ayushi.expensetracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final BalanceService balanceService;
    private final ExchangeRateService exchangeRateService;

    public SettlementService(SettlementRepository settlementRepository,
                             GroupRepository groupRepository,
                             UserRepository userRepository,
                             BalanceService balanceService,
                             ExchangeRateService exchangeRateService) {
        this.settlementRepository = settlementRepository;
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.balanceService = balanceService;
        this.exchangeRateService = exchangeRateService;
    }

    /** Records that the logged-in user paid someone else in the group. */
    @Transactional
    public SettlementResponse recordSettlement(Long groupId, CreateSettlementRequest request,
                                               String payerEmail) {
        User payer = findUser(payerEmail);
        Group group = findGroup(groupId);
        requireMember(group, payer);

        User receiver = userRepository.findByEmail(request.getToEmail())
                .orElseThrow(() -> new IllegalArgumentException("User with that email not found"));
        requireMember(group, receiver);

        if (payer.getId().equals(receiver.getId())) {
            throw new IllegalArgumentException("You cannot settle with yourself");
        }

        // Convert to the group's currency if the payment was made in another one
        String groupCurrency = group.getDefaultCurrency().toUpperCase();
        String paidCurrency = (request.getCurrency() == null || request.getCurrency().isBlank())
                ? groupCurrency : request.getCurrency().trim().toUpperCase();
        BigDecimal originalAmount = request.getAmount().setScale(2, RoundingMode.HALF_UP);

        BigDecimal rate = exchangeRateService.resolveRate(
                paidCurrency, groupCurrency, LocalDate.now(), request.getExchangeRate());
        BigDecimal amount = paidCurrency.equals(groupCurrency)
                ? originalAmount
                : originalAmount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("The converted amount is too small");
        }

        // A payment can't be bigger than what the payer owes, or what the receiver is owed
        Map<Long, BigDecimal> net = balanceService.computeNetBalances(group);
        BigDecimal payerOwes = net.getOrDefault(payer.getId(), BigDecimal.ZERO).negate().max(BigDecimal.ZERO);
        BigDecimal receiverIsOwed = net.getOrDefault(receiver.getId(), BigDecimal.ZERO).max(BigDecimal.ZERO);

        if (amount.compareTo(payerOwes) > 0) {
            throw new IllegalArgumentException("You can pay at most " + groupCurrency + " "
                    + payerOwes.toPlainString() + " in this group");
        }
        if (amount.compareTo(receiverIsOwed) > 0) {
            throw new IllegalArgumentException(receiver.getEmail() + " is only owed " + groupCurrency + " "
                    + receiverIsOwed.toPlainString());
        }

        Settlement settlement = new Settlement();
        settlement.setGroup(group);
        settlement.setFromUser(payer);
        settlement.setToUser(receiver);
        settlement.setAmount(amount);
        settlement.setCurrency(groupCurrency);
        settlement.setOriginalAmount(originalAmount);
        settlement.setOriginalCurrency(paidCurrency);
        settlement.setExchangeRate(rate);

        return toResponse(settlementRepository.save(settlement));
    }

    @Transactional(readOnly = true)
    public List<SettlementResponse> getSettlements(Long groupId, String email) {
        User user = findUser(email);
        Group group = findGroup(groupId);
        requireMember(group, user);

        return settlementRepository.findByGroupIdOrderBySettledAtDesc(groupId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private Group findGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("Group not found"));
    }

    private void requireMember(Group group, User user) {
        boolean isMember = group.getMembers().stream()
                .anyMatch(m -> m.getId().equals(user.getId()));
        if (!isMember) {
            throw new IllegalArgumentException(user.getEmail() + " is not a member of this group");
        }
    }

    private SettlementResponse toResponse(Settlement s) {
        // Rows saved before multi-currency have no currency details: fall back to the group's
        String currency = s.getCurrency() != null ? s.getCurrency() : s.getGroup().getDefaultCurrency();
        BigDecimal originalAmount = s.getOriginalAmount() != null ? s.getOriginalAmount() : s.getAmount();
        String originalCurrency = s.getOriginalCurrency() != null ? s.getOriginalCurrency() : currency;
        BigDecimal rate = s.getExchangeRate() != null ? s.getExchangeRate() : BigDecimal.ONE;

        return new SettlementResponse(s.getId(), s.getFromUser().getEmail(), s.getToUser().getEmail(),
                s.getAmount(), currency, originalAmount, originalCurrency, rate, s.getSettledAt());
    }
}