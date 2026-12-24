package com.ayushi.expensetracker.controller;

import com.ayushi.expensetracker.dto.CreateSettlementRequest;
import com.ayushi.expensetracker.dto.SettlementResponse;
import com.ayushi.expensetracker.service.SettlementService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/groups/{groupId}/settlements")
public class SettlementController {

    private final SettlementService settlementService;

    public SettlementController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @PostMapping
    public ResponseEntity<SettlementResponse> recordSettlement(
            @PathVariable Long groupId,
            @Valid @RequestBody CreateSettlementRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                settlementService.recordSettlement(groupId, request, authentication.getName()));
    }

    @GetMapping
    public ResponseEntity<List<SettlementResponse>> getSettlements(
            @PathVariable Long groupId, Authentication authentication) {
        return ResponseEntity.ok(settlementService.getSettlements(groupId, authentication.getName()));
    }
}