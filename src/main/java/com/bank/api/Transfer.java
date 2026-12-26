package com.bank.api;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
public class Transfer {
    @Id
    private UUID id;
    private String idempotencyKey;
    private UUID sourceId;
    private UUID targetId;
    private BigDecimal amount;
    private Instant createdAt;

    protected Transfer() {}

    public Transfer(String idempotencyKey, UUID sourceId, UUID targetId, BigDecimal amount) {
        this.id = UUID.randomUUID();
        this.idempotencyKey = idempotencyKey;
        this.sourceId = sourceId;
        this.targetId = targetId;
        this.amount = amount;
        this.createdAt = Instant.now();
    }

    boolean matches(UUID source, UUID target, BigDecimal value) {
        return sourceId.equals(source) && targetId.equals(target) && amount.compareTo(value) == 0;
    }

    public UUID getId() { return id; }
    public UUID getSourceId() { return sourceId; }
    public UUID getTargetId() { return targetId; }
    public BigDecimal getAmount() { return amount; }
    public Instant getCreatedAt() { return createdAt; }
}
