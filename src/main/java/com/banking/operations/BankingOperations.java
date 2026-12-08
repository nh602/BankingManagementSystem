package com.banking.operations;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.BankOperations;
import com.banking.database.ConnectionProvider;
import com.banking.database.DBConnection;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account;
import com.banking.model.Customer;
import com.banking.repository.AccountRepository;
import com.banking.repository.CustomerRepository;
import com.banking.repository.TransactionRepository;

/** {@link BankOperations} facade that delegates to the JDBC repositories. */
public class BankingOperations implements BankOperations {
    private static final Logger log = LoggerFactory.getLogger(BankingOperations.class);

    private final CustomerRepository customers;
    private final AccountRepository accounts;
    private final TransactionRepository transactions;

    public BankingOperations() {
        this(DBConnection::getConnection);
    }

    public BankingOperations(ConnectionProvider connections) {
        this(new CustomerRepository(connections), new AccountRepository(connections),
            new TransactionRepository(connections));
    }

    public BankingOperations(CustomerRepository customers, AccountRepository accounts,
            TransactionRepository transactions) {
        this.customers = customers;
        this.accounts = accounts;
        this.transactions = transactions;
    }

    @Override
    public Account createAccount(long customerId, Account.AccountType accountType, BigDecimal initialDeposit) {
        if (accountType == null) {
            throw new IllegalArgumentException("Account type is required.");
        }
        if (initialDeposit == null || initialDeposit.signum() < 0) {
            throw new IllegalArgumentException("Initial deposit must be zero or more.");
        }
        return accounts.create(customerId, accountType, initialDeposit);
    }

    @Override
    public void deleteAccount(long accountNumber) throws InvalidAccountException {
        accounts.delete(accountNumber);
        log.info("Deleted account {}", accountNumber);
    }

    @Override
    public Account updateAccount(long accountNumber, BigDecimal newBalance) throws InvalidAccountException {
        log.info("Setting balance of account {} to {}", accountNumber, newBalance);
        return accounts.updateBalance(accountNumber, newBalance);
    }

    @Override
    public Account getAccountDetails(long accountNumber) throws InvalidAccountException {
        return accounts.findByNumber(accountNumber);
    }

    @Override
    public void deposit(long accountNumber, BigDecimal amount) throws InvalidAccountException {
        log.debug("Deposit requested: {} into account {}", amount, accountNumber);
        transactions.deposit(accountNumber, amount);
    }

    @Override
    public void withdraw(long accountNumber, BigDecimal amount)
            throws InsufficientBalanceException, InvalidAccountException {
        log.debug("Withdrawal requested: {} from account {}", amount, accountNumber);
        transactions.withdraw(accountNumber, amount);
    }

    @Override
    public void transfer(long fromAccountNumber, long toAccountNumber, BigDecimal amount)
            throws InsufficientBalanceException, InvalidAccountException {
        log.debug("Transfer requested: {} from account {} to account {}", amount, fromAccountNumber, toAccountNumber);
        transactions.transfer(fromAccountNumber, toAccountNumber, amount);
    }

    @Override
    public BigDecimal getBalance(long accountNumber) throws InvalidAccountException {
        return accounts.getBalance(accountNumber);
    }

    @Override
    public Customer createCustomer(String name, String email, String phone) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Customer name is required.");
        }
        if (name.length() > 100) {
            throw new IllegalArgumentException("Customer name must be 100 characters or fewer (got %d)."
                .formatted(name.length()));
        }
        if (email != null && !email.isBlank()
                && (email.length() > 100 || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))) {
            throw new IllegalArgumentException("'%s' is not a valid email address (max 100 characters)."
                .formatted(email));
        }
        if (phone != null && phone.length() > 20) {
            throw new IllegalArgumentException("Phone must be 20 characters or fewer (got %d)."
                .formatted(phone.length()));
        }
        return customers.create(name, email, phone);
    }

    @Override
    public void deleteCustomer(long customerId) {
        customers.delete(customerId);
    }

    @Override
    public Customer updateCustomer(long customerId, String name, String email, String phone) {
        return customers.update(customerId, name, email, phone);
    }

    @Override
    public Customer getCustomerDetails(long customerId) {
        return customers.findById(customerId);
    }
}
