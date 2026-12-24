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

import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;

    public SettlementService(SettlementRepository settlementRepository,
                             GroupRepository groupRepository,
                             UserRepository userRepository) {
        this.settlementRepository = settlementRepository;
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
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

        Settlement settlement = new Settlement();
        settlement.setGroup(group);
        settlement.setFromUser(payer);
        settlement.setToUser(receiver);
        settlement.setAmount(request.getAmount().setScale(2, RoundingMode.HALF_UP));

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
        return new SettlementResponse(s.getId(), s.getFromUser().getEmail(),
                s.getToUser().getEmail(), s.getAmount(), s.getSettledAt());
    }
}
