package com.banking.service;

import java.math.BigDecimal;

import com.banking.dto.AccountDTO;
import com.banking.dto.CreateAccountRequest;
import com.banking.dto.CreateCustomerRequest;
import com.banking.dto.CustomerDTO;
import com.banking.dto.DepositRequest;
import com.banking.dto.WithdrawRequest;
import com.banking.dto.TransferRequest;
import com.banking.dto.UpdateAccountBalanceRequest;
import com.banking.dto.UpdateCustomerRequest;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;

/** Interface defining the bank's operations (create account, deposit, withdraw, transfer, ...). */
public interface BankService {
    public AccountDTO createAccount(CreateAccountRequest request);
    public void deleteAccount(long accountNumber)
        throws InvalidAccountException;
    public AccountDTO updateAccount(UpdateAccountBalanceRequest request)
        throws InvalidAccountException;
    public AccountDTO getAccountDetails(long accountNumber) 
        throws InvalidAccountException;

    public void deposit(DepositRequest request)
        throws InvalidAccountException;
    public void withdraw(WithdrawRequest request)
        throws InsufficientBalanceException, InvalidAccountException;
    public void transfer(TransferRequest request)
        throws InsufficientBalanceException, InvalidAccountException;
    
    public BigDecimal getBalance(long accountNumber)
        throws InvalidAccountException;

    public CustomerDTO createCustomer(CreateCustomerRequest request);
    public void deleteCustomer(long customerId);
    public CustomerDTO updateCustomer(UpdateCustomerRequest request);
    public CustomerDTO getCustomerDetails(long customerId);

}   
