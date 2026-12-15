package com.banking.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

import com.banking.model.Account;

/** Account data as exposed by {@link com.banking.service.BankService}; the internal account id is not included. */
public record AccountDTO(long accountNumber, long customerId, Account.AccountType accountType,
        BigDecimal balance, Instant createdAt) {
}
