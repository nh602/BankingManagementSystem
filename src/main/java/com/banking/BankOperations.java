package com.banking;

import java.math.BigDecimal;

import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account;
import com.banking.model.Customer;

/** Interface defining the bank's operations (create account, deposit, withdraw, transfer, ...). */
public interface BankOperations {
    public Account createAccount(long customerId, Account.AccountType accountType, BigDecimal initialDeposit);
    public void deleteAccount(long accountNumber)
        throws InvalidAccountException;
    public Account updateAccount(long accountNumber, BigDecimal newBalance)
        throws InvalidAccountException;
    public Account getAccountDetails(long accountNumber) 
        throws InvalidAccountException;

    public void deposit(long accountNumber, BigDecimal amount)
        throws InvalidAccountException;
    public void withdraw(long accountNumber, BigDecimal amount) 
        throws InsufficientBalanceException, InvalidAccountException;
    public void transfer(long fromAccountNumber, long toAccountNumber, BigDecimal amount) 
        throws InsufficientBalanceException, InvalidAccountException;
    
    public BigDecimal getBalance(long accountNumber)
        throws InvalidAccountException;

    public Customer createCustomer(String name, String email, String phone);
    public void deleteCustomer(long customerId);
    public Customer updateCustomer(long customerId, String name, String email, String phone);
    public Customer getCustomerDetails(long customerId);

}   
