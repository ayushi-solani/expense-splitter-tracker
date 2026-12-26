package com.ayushi.expensetracker.controller;

import com.ayushi.expensetracker.dto.CreateExpenseRequest;
import com.ayushi.expensetracker.dto.ExpenseResponse;
import com.ayushi.expensetracker.service.ExpenseService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    public ResponseEntity<ExpenseResponse> createExpense(
            @Valid @RequestBody CreateExpenseRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(expenseService.createExpense(request, authentication.getName()));
    }

    @GetMapping
    public ResponseEntity<List<ExpenseResponse>> getMyExpenses(Authentication authentication) {
        return ResponseEntity.ok(expenseService.getMyExpenses(authentication.getName()));
    }

    @GetMapping("/{expenseId}")
    public ResponseEntity<ExpenseResponse> getExpense(
            @PathVariable Long expenseId, Authentication authentication) {
        return ResponseEntity.ok(expenseService.getExpense(expenseId, authentication.getName()));
    }

    // Replaces the whole expense: send the same body as when creating it
    @PutMapping("/{expenseId}")
    public ResponseEntity<ExpenseResponse> updateExpense(
            @PathVariable Long expenseId,
            @Valid @RequestBody CreateExpenseRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(expenseService.updateExpense(expenseId, request, authentication.getName()));
    }

    @DeleteMapping("/{expenseId}")
    public ResponseEntity<Void> deleteExpense(
            @PathVariable Long expenseId, Authentication authentication) {
        expenseService.deleteExpense(expenseId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/group/{groupId}")
    public ResponseEntity<List<ExpenseResponse>> getGroupExpenses(
            @PathVariable Long groupId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(expenseService.getGroupExpenses(groupId, authentication.getName()));
    }
}