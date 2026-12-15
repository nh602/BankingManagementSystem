package com.banking.service;

import java.math.BigDecimal;
import java.util.List;

import com.banking.dto.response.AccountDTO;
import com.banking.dto.request.CreateAccountRequest;
import com.banking.dto.request.CreateCustomerRequest;
import com.banking.dto.response.CustomerDTO;
import com.banking.dto.request.DepositRequest;
import com.banking.dto.response.TransactionDTO;
import com.banking.dto.request.WithdrawRequest;
import com.banking.dto.request.TransferRequest;
import com.banking.dto.request.UpdateAccountBalanceRequest;
import com.banking.dto.request.UpdateCustomerRequest;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.exception.InvalidCustomerException;

/**
 * The bank's operations, as seen by the UI layer.
 *
 * <p>Callers pass request objects and receive DTOs; they never see model objects or SQL.
 * Business rules (minimum balances, positive amounts) are enforced below this interface, so a
 * rule violation surfaces as one of the exceptions documented on each method:
 * <ul>
 *   <li>{@link InvalidAccountException} and {@link InsufficientBalanceException} are
 *       <em>checked</em> and must be handled or declared.</li>
 *   <li>{@link InvalidCustomerException}, {@link com.banking.exception.DuplicateCustomerException},
 *       {@link com.banking.exception.AccountNotEmptyException} and
 *       {@link IllegalArgumentException} are <em>unchecked</em>.</li>
 *   <li>{@link com.banking.exception.DataAccessException} (unchecked) means the database failed
 *       unexpectedly; it is not a user mistake.</li>
 * </ul>
 *
 * <p>The production implementation is {@link DefaultBankService}.
 */
public interface BankService {

    // ---- Accounts ----

    /**
     * Opens a new account with a randomly generated account number.
     * A non-zero initial deposit is recorded as an {@code OPENING_DEPOSIT} ledger entry.
     *
     * @param request the owning customer, account type and initial deposit
     * @return the created account
     * @throws IllegalArgumentException if the initial deposit is below the account type's minimum
     * @throws InvalidCustomerException if the customer does not exist
     */
    public AccountDTO createAccount(CreateAccountRequest request);

    /**
     * Deletes an account.
     *
     * @param accountNumber the account to delete
     * @throws InvalidAccountException if no such account exists
     * @throws com.banking.exception.AccountNotEmptyException if the balance is above zero or the
     *         account has transaction history
     */
    public void deleteAccount(long accountNumber)
        throws InvalidAccountException;

    /**
     * Sets an account's balance to an exact value (an administrative override, not a deposit or
     * withdrawal). The difference is recorded as an {@code ADJUSTMENT_UP} or {@code ADJUSTMENT_DOWN}
     * ledger entry.
     *
     * @param request the account number and the new balance
     * @return the account with its new balance
     * @throws InvalidAccountException if no such account exists
     * @throws IllegalArgumentException if the new balance is below the account type's minimum
     */
    public AccountDTO updateAccount(UpdateAccountBalanceRequest request)
        throws InvalidAccountException;

    /**
     * @param accountNumber the account to look up
     * @return the account's details
     * @throws InvalidAccountException if no such account exists
     */
    public AccountDTO getAccountDetails(long accountNumber)
        throws InvalidAccountException;

    /** @return every account, ordered by account number; empty if there are none */
    public List<AccountDTO> listAccounts();

    // ---- Money movement (each is atomic: the balance change and its ledger entry succeed or fail together) ----

    /**
     * Adds money to an account and records a {@code DEPOSIT} ledger entry.
     *
     * @throws InvalidAccountException if no such account exists
     * @throws IllegalArgumentException if the amount is not positive
     */
    public void deposit(DepositRequest request)
        throws InvalidAccountException;

    /**
     * Removes money from an account and records a {@code WITHDRAW} ledger entry.
     *
     * @throws InvalidAccountException if no such account exists
     * @throws InsufficientBalanceException if the withdrawal would take the balance below the
     *         account type's minimum
     * @throws IllegalArgumentException if the amount is not positive
     */
    public void withdraw(WithdrawRequest request)
        throws InsufficientBalanceException, InvalidAccountException;

    /**
     * Moves money between two accounts. Records a {@code TRANSFER_OUT} entry on the source and a
     * {@code TRANSFER_IN} entry on the destination, sharing one transaction reference.
     *
     * @throws InvalidAccountException if either account does not exist
     * @throws InsufficientBalanceException if the source cannot afford the amount
     * @throws IllegalArgumentException if the amount is not positive, or both accounts are the same
     */
    public void transfer(TransferRequest request)
        throws InsufficientBalanceException, InvalidAccountException;

    /**
     * @return the account's transactions, newest first; empty if there are none
     * @throws InvalidAccountException if no such account exists
     */
    public List<TransactionDTO> listTransactions(long accountNumber)
        throws InvalidAccountException;

    /** @return every transaction in the database, newest first; empty if there are none */
    public List<TransactionDTO> listAllTransactions();

    /**
     * @return the account's current balance
     * @throws InvalidAccountException if no such account exists
     */
    public BigDecimal getBalance(long accountNumber)
        throws InvalidAccountException;

    // ---- Customers ----

    /**
     * Creates a customer.
     *
     * @return the created customer, including its generated id
     * @throws com.banking.exception.DuplicateCustomerException if the email is already in use
     */
    public CustomerDTO createCustomer(CreateCustomerRequest request);

    /**
     * @throws InvalidCustomerException if the customer id does not exist, or the customer still
     *         has accounts
     */
    public void deleteCustomer(long customerId);

    /**
     * Replaces a customer's name, email and phone.
     *
     * @throws InvalidCustomerException if the request's customer id does not exist
     * @throws com.banking.exception.DuplicateCustomerException if the new email belongs to another customer
     */
    public CustomerDTO updateCustomer(UpdateCustomerRequest request);

    /** @throws InvalidCustomerException if the customer id does not exist */
    public CustomerDTO getCustomerDetails(long customerId);

    /** @return every customer; empty if there are none */
    public List<CustomerDTO> listCustomers();

}
