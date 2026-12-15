package com.banking.service;

import com.banking.database.connection.ConnectionProvider;
import com.banking.dto.request.CreateAccountRequest;
import com.banking.dto.request.CreateCustomerRequest;
import com.banking.dto.request.DepositRequest;
import com.banking.dto.request.TransferRequest;
import com.banking.dto.request.UpdateAccountBalanceRequest;
import com.banking.dto.request.UpdateCustomerRequest;
import com.banking.dto.request.WithdrawRequest;
import com.banking.dto.response.AccountDTO;
import com.banking.dto.response.CustomerDTO;
import com.banking.dto.response.TransactionDTO;

import java.math.BigDecimal;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.dto.DtoMapper;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.repository.AccountRepository;
import com.banking.repository.CustomerRepository;
import com.banking.repository.TransactionRepository;

/**
 * Default {@link BankService}: a thin facade over the three repositories.
 *
 * <p>It holds no business rules of its own. Each method forwards to a repository
 * ({@link CustomerRepository}, {@link AccountRepository} or {@link TransactionRepository}) and
 * converts the returned model objects to DTOs with {@link DtoMapper}, so the UI never sees the
 * model. Exceptions from the repositories propagate unchanged; see {@link BankService} for the
 * contract of each operation.
 */
public class DefaultBankService implements BankService {
    private static final Logger log = LoggerFactory.getLogger(DefaultBankService.class);

    private final CustomerRepository customers;
    private final AccountRepository accounts;
    private final TransactionRepository transactions;

    /**
     * Production constructor: builds all three repositories over the same connection source.
     *
     * @param connections where each repository obtains its JDBC connections
     */
    public DefaultBankService(ConnectionProvider connections) {
        this(new CustomerRepository(connections), new AccountRepository(connections),
            new TransactionRepository(connections));
    }

    /** Constructor for tests that supply the repositories directly (for example, mocks). */
    public DefaultBankService(CustomerRepository customers, AccountRepository accounts,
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
    public AccountDTO updateAccount(UpdateAccountBalanceRequest request) throws InvalidAccountException {
        log.info("Setting balance of account {} to {}", request.accountNumber(), request.newBalance());
        return DtoMapper.toDTO(accounts.updateBalance(request.accountNumber(), request.newBalance()));
    }

    @Override
    public AccountDTO getAccountDetails(long accountNumber) throws InvalidAccountException {
        return DtoMapper.toDTO(accounts.findByNumber(accountNumber));
    }

    @Override
    public List<AccountDTO> listAccounts() {
        return accounts.findAll().stream().map(DtoMapper::toDTO).toList();
    }

    @Override
    public void deposit(DepositRequest request) throws InvalidAccountException {
        log.debug("Deposit requested: {} into account {}", request.amount(), request.accountNumber());
        transactions.deposit(request.accountNumber(), request.amount());
    }

    @Override
    public void withdraw(WithdrawRequest request)
            throws InsufficientBalanceException, InvalidAccountException {
        log.debug("Withdrawal requested: {} from account {}", request.amount(), request.accountNumber());
        transactions.withdraw(request.accountNumber(), request.amount());
    }

    @Override
    public void transfer(TransferRequest request)
            throws InsufficientBalanceException, InvalidAccountException {
        log.debug("Transfer requested: {} from account {} to account {}", request.amount(), request.fromAccountNumber(), request.toAccountNumber());
        transactions.transfer(request.fromAccountNumber(), request.toAccountNumber(), request.amount());
    }

    @Override
    public List<TransactionDTO> listTransactions(long accountNumber) throws InvalidAccountException {
        return transactions.findByAccountNumber(accountNumber).stream().map(DtoMapper::toDTO).toList();
    }

    @Override
    public List<TransactionDTO> listAllTransactions() {
        return transactions.findAll().stream().map(DtoMapper::toDTO).toList();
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

    @Override
    public List<CustomerDTO> listCustomers() {
        return customers.findAll().stream().map(DtoMapper::toDTO).toList();
    }
}
