package com.bank.api;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BankingService {
    private final AccountRepository accounts;
    private final TransferRepository transfers;

    public BankingService(AccountRepository accounts, TransferRepository transfers) {
        this.accounts = accounts;
        this.transfers = transfers;
    }

    @Transactional
    public Account open(String owner, BigDecimal initialBalance) {
        return accounts.save(new Account(owner, initialBalance));
    }

    @Transactional(readOnly = true)
    public Account get(UUID id) {
        return accounts.findById(id).orElseThrow(BankingException.AccountNotFound::new);
    }

    @Transactional(readOnly = true)
    public Page<Transfer> history(UUID id, Pageable pageable) {
        get(id);
        return transfers.findHistory(id, pageable);
    }

    /**
     * READ_COMMITTED : après l'attente du verrou, on doit voir le virement validé entre-temps par
     * une requête concurrente portant la même clé.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Transfer transfer(String key, UUID sourceId, UUID targetId, BigDecimal amount) {
        if (sourceId.equals(targetId)) {
            throw new BankingException.SameAccount();
        }
        // Toujours verrouiller dans le même ordre : A->B et B->A simultanés ne se bloquent pas.
        boolean sourceFirst = sourceId.compareTo(targetId) < 0;
        Account first = lock(sourceFirst ? sourceId : targetId);
        Account second = lock(sourceFirst ? targetId : sourceId);

        var existing = transfers.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            if (!existing.get().matches(sourceId, targetId, amount)) {
                throw new BankingException.KeyReused();
            }
            return existing.get();
        }
        (sourceFirst ? first : second).debit(amount);
        (sourceFirst ? second : first).credit(amount);
        return transfers.save(new Transfer(key, sourceId, targetId, amount));
    }

    private Account lock(UUID id) {
        return accounts.findAndLock(id).orElseThrow(BankingException.AccountNotFound::new);
    }
}
