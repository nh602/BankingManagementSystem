package com.banking.operations;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.BankOperations;
import com.banking.database.ConnectionProvider;
import com.banking.database.DBConnection;
import com.banking.dto.AccountDTO;
import com.banking.dto.CreateAccountRequest;
import com.banking.dto.CreateCustomerRequest;
import com.banking.dto.CustomerDTO;
import com.banking.dto.DtoMapper;
import com.banking.dto.UpdateCustomerRequest;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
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
    public AccountDTO createAccount(CreateAccountRequest request) {
        return DtoMapper.toDTO(accounts.create(request.customerId(), request.accountType(),
            request.initialDeposit()));
    }

    @Override
    public void deleteAccount(long accountNumber) throws InvalidAccountException {
        accounts.delete(accountNumber);
        log.info("Deleted account {}", accountNumber);
    }

    @Override
    public AccountDTO updateAccount(long accountNumber, BigDecimal newBalance) throws InvalidAccountException {
        log.info("Setting balance of account {} to {}", accountNumber, newBalance);
        return DtoMapper.toDTO(accounts.updateBalance(accountNumber, newBalance));
    }

    @Override
    public AccountDTO getAccountDetails(long accountNumber) throws InvalidAccountException {
        return DtoMapper.toDTO(accounts.findByNumber(accountNumber));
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
    public CustomerDTO createCustomer(CreateCustomerRequest request) {
        return DtoMapper.toDTO(customers.create(request.name(), request.email(), request.phone()));
    }

    @Override
    public void deleteCustomer(long customerId) {
        customers.delete(customerId);
    }

    @Override
    public CustomerDTO updateCustomer(UpdateCustomerRequest request) {
        return DtoMapper.toDTO(customers.update(request.customerId(), request.name(), request.email(),
            request.phone()));
    }

    @Override
    public CustomerDTO getCustomerDetails(long customerId) {
        return DtoMapper.toDTO(customers.findById(customerId));
    }
}
