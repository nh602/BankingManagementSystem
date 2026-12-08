package com.banking.dto;

import com.banking.model.Account;
import com.banking.model.CurrentAccount;
import com.banking.model.Customer;
import com.banking.model.SavingsAccount;

/** Converts domain objects to their response DTOs. Null in, null out. */
public final class DtoMapper {

    private DtoMapper() {
    }

    public static CustomerDTO toDTO(Customer customer) {
        if (customer == null) {
            return null;
        }
        return new CustomerDTO(customer.id(), customer.name(), customer.email(), customer.phone());
    }

    public static AccountDTO toDTO(Account account) {
        if (account == null) {
            return null;
        }
        Account.AccountType type = switch (account) {
            case SavingsAccount s -> Account.AccountType.SAVINGS;
            case CurrentAccount c -> Account.AccountType.CURRENT;
        };
        return new AccountDTO(account.accountNumber(), account.customerId(), type,
            account.balance(), account.createdAt());
    }
}
