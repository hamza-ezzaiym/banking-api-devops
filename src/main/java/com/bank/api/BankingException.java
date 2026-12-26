package com.bank.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Erreurs métier, renvoyées au format RFC 9457 (application/problem+json). */
public abstract class BankingException extends ResponseStatusException {
    protected BankingException(HttpStatus status, String reason) {
        super(status, reason);
    }

    public static class AccountNotFound extends BankingException {
        public AccountNotFound() { super(HttpStatus.NOT_FOUND, "Compte introuvable"); }
    }

    public static class InsufficientFunds extends BankingException {
        public InsufficientFunds() { super(HttpStatus.UNPROCESSABLE_ENTITY, "Solde insuffisant"); }
    }

    public static class SameAccount extends BankingException {
        public SameAccount() { super(HttpStatus.UNPROCESSABLE_ENTITY, "Les deux comptes sont identiques"); }
    }

    public static class KeyReused extends BankingException {
        public KeyReused() { super(HttpStatus.CONFLICT, "Clé d'idempotence déjà utilisée pour un autre virement"); }
    }
}
