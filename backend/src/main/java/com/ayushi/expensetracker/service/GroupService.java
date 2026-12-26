package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.CreateGroupRequest;
import com.ayushi.expensetracker.dto.GroupResponse;
import com.ayushi.expensetracker.entity.Group;
import com.ayushi.expensetracker.entity.User;
import com.ayushi.expensetracker.repository.GroupRepository;
import com.ayushi.expensetracker.repository.SettlementRepository;
import com.ayushi.expensetracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class GroupService {

    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final SettlementRepository settlementRepository;
    private final BalanceService balanceService;

    public GroupService(GroupRepository groupRepository,
                        UserRepository userRepository,
                        SettlementRepository settlementRepository,
                        BalanceService balanceService) {
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.settlementRepository = settlementRepository;
        this.balanceService = balanceService;
    }

    @Transactional
    public GroupResponse createGroup(CreateGroupRequest request, String creatorEmail) {
        User creator = findUser(creatorEmail);

        String currency = (request.getDefaultCurrency() == null || request.getDefaultCurrency().isBlank())
                ? "INR" : request.getDefaultCurrency().trim().toUpperCase(Locale.ROOT);
        if (!currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Invalid currency code: " + request.getDefaultCurrency());
        }

        Group group = new Group(request.getName());
        group.setDefaultCurrency(currency);
        group.setCreatedBy(creator);
        group.getMembers().add(creator);

        return toResponse(groupRepository.save(group));
    }

    @Transactional
    public GroupResponse addMember(Long groupId, String memberEmail, String callerEmail) {
        User caller = findUser(callerEmail);
        Group group = findGroup(groupId);
        requireMember(group, caller);

        User member = userRepository.findByEmail(memberEmail)
                .orElseThrow(() -> new IllegalArgumentException("User with that email not found"));
        if (isMember(group, member)) {
            throw new IllegalArgumentException(memberEmail + " is already a member of this group");
        }

        group.getMembers().add(member);
        return toResponse(groupRepository.save(group));
    }

    @Transactional(readOnly = true)
    public GroupResponse getGroup(Long groupId, String email) {
        User user = findUser(email);
        Group group = findGroup(groupId);
        requireMember(group, user);
        return toResponse(group);
    }

    /** For other services that have already checked membership (package-private on purpose). */
    @Transactional(readOnly = true)
    GroupResponse getGroup(Long groupId) {
        return toResponse(findGroup(groupId));
    }

    @Transactional(readOnly = true)
    public List<GroupResponse> getGroupsForUser(String userEmail) {
        User user = findUser(userEmail);
        return user.getGroups().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    /** Leaving needs a zero balance. The last person to leave deletes the group. */
    @Transactional
    public void leaveGroup(Long groupId, String email) {
        User user = findUser(email);
        Group group = findGroup(groupId);
        requireMember(group, user);

        BigDecimal net = balanceService.computeNetBalances(group).getOrDefault(user.getId(), BigDecimal.ZERO);
        if (net.signum() != 0) {
            throw new IllegalArgumentException("Settle up before leaving: your balance in this group is "
                    + group.getDefaultCurrency() + " " + net.toPlainString()
                    + " (positive means you are owed, negative means you owe)");
        }

        group.getMembers().removeIf(m -> m.getId().equals(user.getId()));

        if (group.getMembers().isEmpty()) {
            deleteGroupData(group);
            return;
        }

        // If the creator leaves, the member with the lowest id becomes the creator
        if (group.getCreatedBy() != null && group.getCreatedBy().getId().equals(user.getId())) {
            group.setCreatedBy(group.getMembers().stream()
                    .min(Comparator.comparing(User::getId))
                    .orElse(null));
        }
        groupRepository.save(group);
    }

    /** Only the creator can delete, and only once everyone is settled up. */
    @Transactional
    public void deleteGroup(Long groupId, String email) {
        User user = findUser(email);
        Group group = findGroup(groupId);
        requireMember(group, user);

        if (group.getCreatedBy() != null && !group.getCreatedBy().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Only the person who created the group can delete it ("
                    + group.getCreatedBy().getEmail() + ")");
        }

        Map<Long, BigDecimal> net = balanceService.computeNetBalances(group);
        boolean allSettled = net.values().stream().allMatch(v -> v.signum() == 0);
        if (!allSettled) {
            throw new IllegalArgumentException("Everyone must be settled up before the group can be deleted");
        }

        deleteGroupData(group);
    }

    private void deleteGroupData(Group group) {
        // Settlements reference the group, so they go first. Expenses and splits are removed by cascade.
        settlementRepository.deleteAll(settlementRepository.findByGroupId(group.getId()));
        settlementRepository.flush();
        groupRepository.delete(group);
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private Group findGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("Group not found"));
    }

    private boolean isMember(Group group, User user) {
        return group.getMembers().stream().anyMatch(m -> m.getId().equals(user.getId()));
    }

    private void requireMember(Group group, User user) {
        if (!isMember(group, user)) {
            throw new IllegalArgumentException("You are not a member of this group");
        }
    }

    private GroupResponse toResponse(Group group) {
        List<String> emails = group.getMembers().stream()
                .map(User::getEmail)
                .sorted()
                .collect(Collectors.toList());
        return new GroupResponse(group.getId(), group.getName(), group.getDefaultCurrency(),
                group.getCreatedBy() != null ? group.getCreatedBy().getEmail() : null, emails);
    }
}