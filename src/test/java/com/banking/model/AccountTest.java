package com.banking.model;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/** Tests Account's shared logic (via a concrete subclass). */
class AccountTest {

    @Test @Disabled("TODO")
    void deposit_positiveAmount_increasesBalance() {
        
    }

    @Test @Disabled("TODO")
    void deposit_zeroOrNegative_throwsIllegalArgument() { }

    @Test @Disabled("TODO")
    void withdraw_validAmount_decreasesBalance() { }

    @Test @Disabled("TODO")
    void withdraw_moreThanBalance_throwsInsufficientBalance() { }

    @Test @Disabled("TODO")
    void withdraw_zeroOrNegative_throwsIllegalArgument() { }

    @Test @Disabled("TODO")
    void equals_sameAccountNumber_areEqual() { }

    @Test @Disabled("TODO")
    void equals_differentAccountNumber_notEqual() { }

    @Test @Disabled("TODO")
    void hashCode_equalAccounts_haveSameHashCode() { }
}
