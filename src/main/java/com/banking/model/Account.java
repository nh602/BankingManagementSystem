package com.banking.model;

import java.math.BigDecimal;

import java.time.Instant;

import com.banking.exception.InsufficientBalanceException;

/**
 * Immutable view of a bank account. Operations that change the balance return a
 * new Account; the caller is responsible for persisting it.
 *
 * Intended flow:
 *      1. Some UI or code flow will trigger account creation
 *      2. Create in the database first (auto-increment ID, random account number, createdAt)
 *      3. Create the java object after database success
 *      4. If java-side creation fails, delete the DB row
 */
public sealed interface Account permits CurrentAccount, SavingsAccount {

    /** Mirrors the account.account_type ENUM column. */
    enum AccountType {
        SAVINGS,
        CURRENT
    }

    long accountId();           // DB primary key (auto-increment)
    long accountNumber();       // app-generated random number, unique
    long customerId();
    BigDecimal balance();
    Instant createdAt();        // DB value

    /** Builds the concrete Account subtype matching the given type (e.g. from a DB row). */
    static Account of(AccountType type, long accountId, long accountNumber, long customerId,
                      BigDecimal balance, Instant createdAt) {
        return switch (type) {
            case SAVINGS -> new SavingsAccount(accountId, accountNumber, customerId, balance, createdAt);
            case CURRENT -> new CurrentAccount(accountId, accountNumber, customerId, balance, createdAt);
        };
    }

    /** Returns a copy of this account, same concrete type, with the given balance. */
    Account withBalance(BigDecimal newBalance);

    default Account deposit(BigDecimal amount) {
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Deposit amount must be positive.");
        }
        return withBalance(balance().add(amount));
    }

    default Account withdraw(BigDecimal amount) throws InsufficientBalanceException {
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be positive.");
        }
        if (amount.compareTo(balance()) > 0) {
            throw new InsufficientBalanceException("Insufficient funds for withdrawal.");
        }
        return withBalance(balance().subtract(amount));
    }
}
