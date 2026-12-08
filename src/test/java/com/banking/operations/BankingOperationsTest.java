package com.banking.operations;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Tests the JDBC implementation against mocked JDBC types.
 * Needs BankingOperations to receive its Connection (e.g. via constructor) instead of
 * calling DBConnection.getConnection() directly.
 */
@ExtendWith(MockitoExtension.class)
class BankingOperationsTest {

    @Mock Connection conn;
    @Mock PreparedStatement ps;
    @Mock ResultSet rs;

    // Customers
    @Test @Disabled("TODO")
    void createCustomer_insertsRowAndReturnsCustomerWithGeneratedId() { }

    @Test @Disabled("TODO")
    void getCustomerDetails_readsRowFromResultSet() { }

    @Test @Disabled("TODO")
    void updateCustomer_executesUpdateWithNewValues() { }

    @Test @Disabled("TODO")
    void deleteCustomer_executesDelete() { }

    // Accounts
    @Test @Disabled("TODO")
    void createAccount_insertsRowAndReturnsAccount() { }

    @Test @Disabled("TODO")
    void getAccountDetails_unknownAccount_throwsInvalidAccount() { }

    @Test @Disabled("TODO")
    void getBalance_readsBalanceFromResultSet() { }

    @Test @Disabled("TODO")
    void deleteAccount_unknownAccount_throwsInvalidAccount() { }

    // Money movement
    @Test @Disabled("TODO")
    void deposit_updatesBalanceAndRecordsTransaction() { }

    @Test @Disabled("TODO")
    void withdraw_insufficientFunds_throwsInsufficientBalance() { }

    @Test @Disabled("TODO")
    void transfer_success_commits() { }

    @Test @Disabled("TODO")
    void transfer_secondUpdateFails_rollsBack() { }

    @Test @Disabled("TODO")
    void anyOperation_sqlException_isHandledOrWrapped() { }
}
