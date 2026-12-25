package com.ayushi.expensetracker.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "settlements")
public class Settlement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "group_id")
    private Group group;

    @ManyToOne(optional = false)
    @JoinColumn(name = "from_user_id")
    private User fromUser; // who pays

    @ManyToOne(optional = false)
    @JoinColumn(name = "to_user_id")
    private User toUser; // who receives

    // Amount in the group's currency. This is what balances use.
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    // Group currency at the time of payment (nullable so older rows still load)
    @Column(length = 3)
    private String currency;

    // What was actually paid, if it was in a different currency
    @Column(precision = 12, scale = 2)
    private BigDecimal originalAmount;

    @Column(length = 3)
    private String originalCurrency;

    @Column(precision = 18, scale = 8)
    private BigDecimal exchangeRate;

    @Column(nullable = false)
    private LocalDateTime settledAt = LocalDateTime.now();

    public Settlement() {}

    public Long getId() { return id; }
    public Group getGroup() { return group; }
    public void setGroup(Group group) { this.group = group; }
    public User getFromUser() { return fromUser; }
    public void setFromUser(User fromUser) { this.fromUser = fromUser; }
    public User getToUser() { return toUser; }
    public void setToUser(User toUser) { this.toUser = toUser; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getOriginalAmount() { return originalAmount; }
    public void setOriginalAmount(BigDecimal originalAmount) { this.originalAmount = originalAmount; }
    public String getOriginalCurrency() { return originalCurrency; }
    public void setOriginalCurrency(String originalCurrency) { this.originalCurrency = originalCurrency; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }
    public LocalDateTime getSettledAt() { return settledAt; }
    public void setSettledAt(LocalDateTime settledAt) { this.settledAt = settledAt; }
}