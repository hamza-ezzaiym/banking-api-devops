package com.bank.api;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
public class Account {
    @Id
    private UUID id;
    private String owner;
    private BigDecimal balance;
    private Instant createdAt;

    protected Account() {}

    public Account(String owner, BigDecimal initialBalance) {
        this.id = UUID.randomUUID();
        this.owner = owner;
        this.balance = initialBalance;
        this.createdAt = Instant.now();
    }

    void debit(BigDecimal amount) {
        if (balance.compareTo(amount) < 0) {
            throw new BankingException.InsufficientFunds();
        }
        balance = balance.subtract(amount);
    }

    void credit(BigDecimal amount) {
        balance = balance.add(amount);
    }

    public UUID getId() { return id; }
    public String getOwner() { return owner; }
    public BigDecimal getBalance() { return balance; }
}
