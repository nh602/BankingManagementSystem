package com.banking.service;

import java.math.BigDecimal;
import java.util.List;

import com.banking.dto.AccountDTO;
import com.banking.dto.CreateAccountRequest;
import com.banking.dto.CreateCustomerRequest;
import com.banking.dto.CustomerDTO;
import com.banking.dto.DepositRequest;
import com.banking.dto.TransactionDTO;
import com.banking.dto.WithdrawRequest;
import com.banking.dto.TransferRequest;
import com.banking.dto.UpdateAccountBalanceRequest;
import com.banking.dto.UpdateCustomerRequest;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.exception.InvalidCustomerException;

/** Interface defining the bank's operations (create account, deposit, withdraw, transfer, ...). */
public interface BankService {
    public AccountDTO createAccount(CreateAccountRequest request);
    public void deleteAccount(long accountNumber)
        throws InvalidAccountException;
    public AccountDTO updateAccount(UpdateAccountBalanceRequest request)
        throws InvalidAccountException;
    public AccountDTO getAccountDetails(long accountNumber) 
        throws InvalidAccountException;
    public List<AccountDTO> listAccounts();

    public void deposit(DepositRequest request)
        throws InvalidAccountException;
    public void withdraw(WithdrawRequest request)
        throws InsufficientBalanceException, InvalidAccountException;
    public void transfer(TransferRequest request)
        throws InsufficientBalanceException, InvalidAccountException;
    
    /** @return the account's transactions, newest first; empty if there are none */
    public List<TransactionDTO> listTransactions(long accountNumber)
        throws InvalidAccountException;

    /** @return every transaction in the database, newest first; empty if there are none */
    public List<TransactionDTO> listAllTransactions();

    public BigDecimal getBalance(long accountNumber)
        throws InvalidAccountException;

    public CustomerDTO createCustomer(CreateCustomerRequest request);
    /** @throws InvalidCustomerException if the customer id does not exist */
    public void deleteCustomer(long customerId);
    /** @throws InvalidCustomerException if the request's customer id does not exist */
    public CustomerDTO updateCustomer(UpdateCustomerRequest request);
    /** @throws InvalidCustomerException if the customer id does not exist */
    public CustomerDTO getCustomerDetails(long customerId);
    public List<CustomerDTO> listCustomers();

}   
