package com.ayushi.expensetracker.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class CreateExpenseRequest {

    // null means a personal (non-group) expense
    private Long groupId;

    @NotBlank
    private String description;

    // Required for personal and EQUAL expenses. For ITEMIZED it is computed from the items.
    // This is the amount in the currency it was paid in.
    @DecimalMin(value = "0.01", message = "Amount must be positive")
    private BigDecimal amount;

    // Currency it was paid in. Defaults to the group's currency (or INR for personal expenses).
    private String currency;

    // Optional. If the currency differs from the group's, this overrides the looked-up rate.
    // 1 unit of "currency" = exchangeRate units of the group's currency.
    private BigDecimal exchangeRate;

    @NotBlank
    private String category;

    @NotNull
    private LocalDate expenseDate;

    // Group expenses only. Defaults to EQUAL.
    private SplitType splitType;

    // EQUAL: who shares the expense. Empty means all group members.
    private List<String> splitAmongEmails;

    // ITEMIZED only
    private List<ItemRequest> items;
    private BigDecimal extraCharges; // tax + tip, shared in proportion to each person's items

    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public LocalDate getExpenseDate() { return expenseDate; }
    public void setExpenseDate(LocalDate expenseDate) { this.expenseDate = expenseDate; }
    public SplitType getSplitType() { return splitType; }
    public void setSplitType(SplitType splitType) { this.splitType = splitType; }
    public List<String> getSplitAmongEmails() { return splitAmongEmails; }
    public void setSplitAmongEmails(List<String> splitAmongEmails) { this.splitAmongEmails = splitAmongEmails; }
    public List<ItemRequest> getItems() { return items; }
    public void setItems(List<ItemRequest> items) { this.items = items; }
    public BigDecimal getExtraCharges() { return extraCharges; }
    public void setExtraCharges(BigDecimal extraCharges) { this.extraCharges = extraCharges; }
}