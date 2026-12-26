package com.bank.api;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TransferRepository extends JpaRepository<Transfer, UUID> {
    Optional<Transfer> findByIdempotencyKey(String key);

    @Query("select t from Transfer t where t.sourceId = :id or t.targetId = :id order by t.createdAt desc")
    Page<Transfer> findHistory(UUID id, Pageable pageable);
}
