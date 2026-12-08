package com.banking.exception;

/** An account with a balance or transaction history cannot be deleted. */
public class AccountNotEmptyException extends IllegalStateException {
    public AccountNotEmptyException(String message) {
        super(message);
    }
}
