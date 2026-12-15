package com.banking.dto;

import com.banking.dto.response.AccountDTO;
import com.banking.dto.response.CustomerDTO;
import com.banking.dto.response.TransactionDTO;

import com.banking.model.Account;
import com.banking.model.Customer;
import com.banking.model.Transaction;

/** Converts domain objects to their response DTOs. */
public final class DtoMapper {

    private DtoMapper() {
    }

    public static CustomerDTO toDTO(Customer customer) {
        return new CustomerDTO(customer.id(), customer.name(), customer.email(), customer.phone());
    }

    public static TransactionDTO toDTO(Transaction transaction) {
        return new TransactionDTO(transaction.transactionType(), transaction.amount(),
            transaction.transactionReference(), transaction.createdAt());
    }

    public static AccountDTO toDTO(Account account) {
        return new AccountDTO(account.accountNumber(), account.customerId(), account.accountType(),
            account.balance(), account.createdAt());
    }
}
