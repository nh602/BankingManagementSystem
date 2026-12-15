package com.banking.dto.request;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.banking.model.Account.AccountType;

class RequestValidationTest {

    private static final String NAME_REQUIRED = "Customer name is required.";

    private static String repeat(int n) {
        return "a".repeat(n);
    }

    private static void assertRejected(String message, Runnable construction) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, construction::run);
        assertEquals(message, e.getMessage());
    }

    @Test
    void createCustomer_validInput_keepsFields() {
        CreateCustomerRequest r = new CreateCustomerRequest("Ada", "ada@x.com", "555");

        assertEquals("Ada", r.name());
        assertEquals("ada@x.com", r.email());
        assertEquals("555", r.phone());
    }

    @Test
    void name_nullOrBlank_rejected() {
        for (String bad : new String[] {null, "  "}) {
            assertRejected(NAME_REQUIRED, () -> new CreateCustomerRequest(bad, null, null));
            assertRejected(NAME_REQUIRED, () -> new UpdateCustomerRequest(1L, bad, null, null));
        }
    }

    @Test
    void name_boundary() {
        assertDoesNotThrow(() -> new CreateCustomerRequest(repeat(100), null, null));
        assertRejected("Customer name must be 100 characters or fewer (got 101).",
            () -> new CreateCustomerRequest(repeat(101), null, null));
        assertRejected("Customer name must be 100 characters or fewer (got 101).",
            () -> new UpdateCustomerRequest(1L, repeat(101), null, null));
    }

    @Test
    void phone_boundary() {
        assertDoesNotThrow(() -> new CreateCustomerRequest("Ada", null, repeat(20)));
        assertDoesNotThrow(() -> new CreateCustomerRequest("Ada", null, null));
        assertRejected("Phone must be 20 characters or fewer (got 21).",
            () -> new CreateCustomerRequest("Ada", null, repeat(21)));
    }

    @Test
    void email_optional() {
        for (String ok : new String[] {null, "", "   "}) {
            assertDoesNotThrow(() -> new CreateCustomerRequest("Ada", ok, null));
        }
    }

    @Test
    void email_invalid() {
        assertRejected("'not-an-email' is not a valid email address (max 100 characters).",
            () -> new CreateCustomerRequest("Ada", "not-an-email", null));

        String email101 = repeat(101 - "@x.com".length()) + "@x.com";
        assertEquals(101, email101.length());
        assertRejected("'%s' is not a valid email address (max 100 characters).".formatted(email101),
            () -> new UpdateCustomerRequest(1L, "Ada", email101, null));
        assertDoesNotThrow(() -> new CreateCustomerRequest("Ada", repeat(100 - "@x.com".length()) + "@x.com", null));
    }

    @Test
    void createAccount_nullType_rejected() {
        assertRejected("Account type is required.",
            () -> new CreateAccountRequest(7L, null, BigDecimal.TEN));
    }

    @Test
    void createAccount_deposit() {
        assertDoesNotThrow(() -> new CreateAccountRequest(7L, AccountType.SAVINGS, BigDecimal.ZERO));
        assertRejected("Initial deposit must be zero or more.",
            () -> new CreateAccountRequest(7L, AccountType.SAVINGS, new BigDecimal("-0.01")));
        assertRejected("Initial deposit must be zero or more.",
            () -> new CreateAccountRequest(7L, AccountType.SAVINGS, null));
    }
    @Test
    void depositRequest_validAmount_accepted() {
        for (String amount : new String[] {"0.01", "10", "10.50", "9999999999999.99"}) {
            BigDecimal value = new BigDecimal(amount);
            DepositRequest request = new DepositRequest(1L, value);
            assertEquals(1L, request.accountNumber());
            assertEquals(value, request.amount());
        }
    }

    @Test
    void depositRequest_zeroNegativeOrNull_rejected() {
        for (BigDecimal amount : new BigDecimal[] {BigDecimal.ZERO, new BigDecimal("-0.01"), null}) {
            assertRejected("Amount must be greater than zero.", () -> new DepositRequest(1L, amount));
        }
    }

    @Test
    void depositRequest_threeDecimals_rejected() {
        assertRejected("Amount can have at most 2 decimal places.",
            () -> new DepositRequest(1L, new BigDecimal("10.005")));
    }

    @Test
    void depositRequest_trailingZerosBeyondTwoPlaces_accepted() {
        BigDecimal amount = new BigDecimal("10.500");
        assertEquals(amount, new DepositRequest(1L, amount).amount());
    }

    @Test
    void depositRequest_moreThan13IntegerDigits_rejected() {
        assertRejected("Amount is too large.",
            () -> new DepositRequest(1L, new BigDecimal("10000000000000.00")));
    }

    @Test
    void withdrawRequest_positiveAccepted_zeroNegativeOrNullRejected() {
        for (String amount : new String[] {"0.01", "10", "10.50", "9999999999999.99"}) {
            BigDecimal value = new BigDecimal(amount);
            WithdrawRequest request = new WithdrawRequest(1L, value);
            assertEquals(1L, request.accountNumber());
            assertEquals(value, request.amount());
        }
        for (BigDecimal amount : new BigDecimal[] {BigDecimal.ZERO, new BigDecimal("-0.01"), null}) {
            assertRejected("Amount must be greater than zero.", () -> new WithdrawRequest(1L, amount));
        }
    }

    @Test
    void transferRequest_positiveAccepted_zeroNegativeOrNullRejected() {
        for (String amount : new String[] {"0.01", "10", "10.50", "9999999999999.99"}) {
            BigDecimal value = new BigDecimal(amount);
            assertEquals(value, new TransferRequest(1L, 2L, value).amount());
        }
        for (BigDecimal amount : new BigDecimal[] {BigDecimal.ZERO, new BigDecimal("-0.01"), null}) {
            assertRejected("Amount must be greater than zero.", () -> new TransferRequest(1L, 2L, amount));
        }
    }

    @Test
    void transferRequest_sameAccount_rejected() {
        assertRejected("Cannot transfer to the same account.",
            () -> new TransferRequest(1L, 1L, BigDecimal.TEN));
        assertRejected("Amount must be greater than zero.",
            () -> new TransferRequest(1L, 1L, null));
        assertRejected("Amount can have at most 2 decimal places.",
            () -> new TransferRequest(1L, 1L, new BigDecimal("10.005")));
    }

    @Test
    void transferRequest_differentAccounts_accepted() {
        TransferRequest request = new TransferRequest(1L, 2L, BigDecimal.TEN);
        assertEquals(1L, request.fromAccountNumber());
        assertEquals(2L, request.toAccountNumber());
        assertEquals(BigDecimal.TEN, request.amount());
    }

    @Test
    void updateAccountBalanceRequest_zeroAccepted_negativeAndNullRejected() {
        UpdateAccountBalanceRequest request = new UpdateAccountBalanceRequest(1L, BigDecimal.ZERO);
        assertEquals(1L, request.accountNumber());
        assertEquals(BigDecimal.ZERO, request.newBalance());
        for (BigDecimal amount : new BigDecimal[] {new BigDecimal("-0.01"), null}) {
            assertRejected("Balance must be zero or more.",
                () -> new UpdateAccountBalanceRequest(1L, amount));
        }
    }

    @Test
    void updateAccountBalanceRequest_threeDecimals_rejected() {
        assertRejected("Amount can have at most 2 decimal places.",
            () -> new UpdateAccountBalanceRequest(1L, new BigDecimal("10.005")));
    }

    @Test
    void createAccountRequest_threeDecimalDeposit_rejected() {
        assertRejected("Amount can have at most 2 decimal places.",
            () -> new CreateAccountRequest(7L, AccountType.SAVINGS, new BigDecimal("10.005")));
    }

    @Test
    void createCustomerRequest_blankEmailAndPhone_becomeNull() {
        CreateCustomerRequest request = new CreateCustomerRequest("Ada", "   ", "");
        assertNull(request.email());
        assertNull(request.phone());
    }

    @Test
    void updateCustomerRequest_blankEmail_becomesNull() {
        UpdateCustomerRequest request = new UpdateCustomerRequest(1L, "Ada", "   ", " ");
        assertNull(request.email());
        assertNull(request.phone());
    }

    @Test
    void createCustomerRequest_nonBlankValuesUnchanged() {
        CreateCustomerRequest request = new CreateCustomerRequest(" Ada ", "ada@x.com", " 555 ");
        assertEquals(" Ada ", request.name());
        assertEquals("ada@x.com", request.email());
        assertEquals(" 555 ", request.phone());
    }
}
