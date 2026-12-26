package com.ayushi.expensetracker.controller;

import com.ayushi.expensetracker.dto.AddMemberRequest;
import com.ayushi.expensetracker.dto.CreateGroupRequest;
import com.ayushi.expensetracker.dto.GroupResponse;
import com.ayushi.expensetracker.service.GroupService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupService groupService;

    public GroupController(GroupService groupService) {
        this.groupService = groupService;
    }

    @PostMapping
    public ResponseEntity<GroupResponse> createGroup(
            @Valid @RequestBody CreateGroupRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(groupService.createGroup(request, authentication.getName()));
    }

    @PostMapping("/{groupId}/members")
    public ResponseEntity<GroupResponse> addMember(
            @PathVariable Long groupId,
            @Valid @RequestBody AddMemberRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(groupService.addMember(groupId, request.getEmail(), authentication.getName()));
    }

    @GetMapping("/{groupId}")
    public ResponseEntity<GroupResponse> getGroup(
            @PathVariable Long groupId, Authentication authentication) {
        return ResponseEntity.ok(groupService.getGroup(groupId, authentication.getName()));
    }

    @GetMapping
    public ResponseEntity<List<GroupResponse>> getMyGroups(Authentication authentication) {
        return ResponseEntity.ok(groupService.getGroupsForUser(authentication.getName()));
    }

    // Leave the group (balance must be zero)
    @DeleteMapping("/{groupId}/members/me")
    public ResponseEntity<Void> leaveGroup(@PathVariable Long groupId, Authentication authentication) {
        groupService.leaveGroup(groupId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    // Delete the group (creator only, everyone settled up)
    @DeleteMapping("/{groupId}")
    public ResponseEntity<Void> deleteGroup(@PathVariable Long groupId, Authentication authentication) {
        groupService.deleteGroup(groupId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}