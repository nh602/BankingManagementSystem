package com.banking;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Tests the REPL/dispatch logic in Main against a mocked BankOperations.
 * Needs Main to accept a BankOperations (instead of the static `bo` field set to null)
 * and InputUtility to be able to read scripted input.
 */
@ExtendWith(MockitoExtension.class)
class MainTest {

    @Mock BankOperations bank;

    @Test @Disabled("TODO")
    void replHelper_menuChoices_mapToExpectedBankOp() { }

    @Test @Disabled("TODO")
    void createAccount_callsBankCreateAccountWithParsedInput() { }

    @Test @Disabled("TODO")
    void deposit_callsBankDeposit() { }

    @Test @Disabled("TODO")
    void withdraw_insufficientBalance_reportsErrorAndContinues() { }

    @Test @Disabled("TODO")
    void getAccount_invalidAccount_reportsErrorAndContinues() { }

    @Test @Disabled("TODO")
    void transfer_callsBankTransferWithBothAccounts() { }

    @Test @Disabled("TODO")
    void createCustomer_callsBankCreateCustomer() { }
}
