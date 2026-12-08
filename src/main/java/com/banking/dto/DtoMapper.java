package com.banking.dto;

import com.banking.model.Account;
import com.banking.model.Customer;

/** Converts domain objects to their response DTOs. */
public final class DtoMapper {

    private DtoMapper() {
    }

    public static CustomerDTO toDTO(Customer customer) {
        return new CustomerDTO(customer.id(), customer.name(), customer.email(), customer.phone());
    }

    public static AccountDTO toDTO(Account account) {
        return new AccountDTO(account.accountNumber(), account.customerId(), account.accountType(),
            account.balance(), account.createdAt());
    }
}
