package com.banking.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.banking.model.Account;
import com.banking.model.CurrentAccount;
import com.banking.model.Customer;
import com.banking.model.SavingsAccount;

class DtoMapperTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void toDTO_customer_copiesAllFields() {
        CustomerDTO dto = DtoMapper.toDTO(new Customer(5L, "Ada", "ada@x.com", "555"));

        assertEquals(new CustomerDTO(5L, "Ada", "ada@x.com", "555"), dto);
    }

    @Test
    void toDTO_savingsAccount_mapsTypeSavings() {
        Account savings = new SavingsAccount(1L, 1234567890L, 7L, new BigDecimal("150.00"), CREATED);

        assertEquals(
            new AccountDTO(1234567890L, 7L, Account.AccountType.SAVINGS, new BigDecimal("150.00"), CREATED),
            DtoMapper.toDTO(savings));
    }

    @Test
    void toDTO_currentAccount_mapsTypeCurrent() {
        Account current = new CurrentAccount(2L, 1234567891L, 7L, new BigDecimal("20.00"), CREATED);

        assertEquals(
            new AccountDTO(1234567891L, 7L, Account.AccountType.CURRENT, new BigDecimal("20.00"), CREATED),
            DtoMapper.toDTO(current));
    }

    @Test
    void toDTO_nullInputs_returnNull() {
        assertNull(DtoMapper.toDTO((Customer) null));
        assertNull(DtoMapper.toDTO((Account) null));
    }

    @Test
    void accountDTO_doesNotExposeInternalAccountId() {
        List<String> names = Arrays.stream(AccountDTO.class.getRecordComponents())
            .map(RecordComponent::getName)
            .toList();

        assertEquals(List.of("accountNumber", "customerId", "accountType", "balance", "createdAt"), names);
    }
}
