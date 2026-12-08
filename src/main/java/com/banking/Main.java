package com.banking;

import java.math.BigDecimal;
import java.util.ArrayList;

import com.banking.database.DBConnection;
import com.banking.service.BankService;
import com.banking.dto.*;
import com.banking.exception.DataAccessException;
import com.banking.model.Account;
import com.banking.service.DefaultBankService;
import com.banking.cli.ConsoleInput;

public class Main {
    static BankService bo = null;

    enum BANK_OP {
        CREATE_ACCOUNT,
        UPDATE_ACCOUNT,
        READ_ACCOUNT,
        DELETE_ACCOUNT,
        TRANSFER_FUNDS,
        WITHDRAW_FUNDS,
        DEPOSIT_FUNDS,
        CREATE_CUSTOMER,
        UPDATE_CUSTOMER,
        READ_CUSTOMER,
        DELETE_CUSTOMER,
        LIST_CUSTOMERS
    }

    // REPL for handling account ops
    private static BANK_OP accountReplHelper() {
        BANK_OP out = null;
        do {
            System.out.println("1. CREATE Account");
            System.out.println("2. UPDATE Account");
            System.out.println("3. READ Account");
            System.out.println("4. DELETE Account");
            System.out.println("5. Go back");

            int option = ConsoleInput.getIntInput("? ");
            switch (option) {
                case 1:
                    out = BANK_OP.CREATE_ACCOUNT;
                    break;
                case 2:
                    out = BANK_OP.UPDATE_ACCOUNT;
                    break;
                case 3:
                    out = BANK_OP.READ_ACCOUNT;
                    break;
                case 4:
                    out = BANK_OP.DELETE_ACCOUNT;
                    break;
                case 5:
                    return null; // short circuit method to go back
                default:
                    System.out.println("Error: expected 1-5");
            }
        } while(out == null);

        return out;
    }

    // REPL for handling funds
    private static BANK_OP fundsReplHelper() {
        BANK_OP out = null;
        do {
            System.out.println("1. TRANSFER Funds");
            System.out.println("2. WITHDRAW Funds");
            System.out.println("3. DEPOSIT Funds");
            System.out.println("4. Go back");

            int option = ConsoleInput.getIntInput("? ");
            switch (option) {
                case 1:
                    out = BANK_OP.TRANSFER_FUNDS;
                    break;
                case 2:
                    out = BANK_OP.WITHDRAW_FUNDS;
                    break;
                case 3:
                    out = BANK_OP.DEPOSIT_FUNDS;
                    break;
                case 4:
                    return null;
                default:
                    System.out.println("Error: expected 1-4");
            }
        } while (out == null);

        return out;
    }

    // REPL for customer ops 
    private static BANK_OP customerReplHelper() {
        BANK_OP out = null;
        do {
            System.out.println("1. CREATE Customer");
            System.out.println("2. UPDATE Customer");
            System.out.println("3. READ Customer");
            System.out.println("4. DELETE Customer");
            System.out.println("5. LIST Customers");
            System.out.println("6. Go back");

            int option = ConsoleInput.getIntInput("? ");
            switch (option) {
                case 1:
                    out = BANK_OP.CREATE_CUSTOMER;
                    break;
                case 2:
                    out = BANK_OP.UPDATE_CUSTOMER;
                    break;
                case 3:
                    out = BANK_OP.READ_CUSTOMER;
                    break;
                case 4:
                    out = BANK_OP.DELETE_CUSTOMER;
                    break;
                case 5:
                    out = BANK_OP.LIST_CUSTOMERS;
                    break;
                case 6:
                    return null;
                default:
                    System.out.println("Error: expected 1-6");
            }
        } while (out == null);

        return out;
    }

    public static BANK_OP replHelper() {
        BANK_OP out = null;

        do {
            System.out.println("1. Account Ops");
            System.out.println("2. Manage Funds");
            System.out.println("3. Customer Ops");

            int op1 = ConsoleInput.getIntInput("? ");
            switch(op1) {
                case 1:
                    // handle bank account CRUD operations
                    out = accountReplHelper();
                    break;
                case 2:
                    // handle fund management operations (transfer, dep, withdraw)
                    out = fundsReplHelper();
                    break;
                case 3:
                    // Handle customer CRUD operations
                    out = customerReplHelper();
                    break;
                default:
                    System.out.println("Error: choice needs to be between 1-3");
            }
        } while(out == null);

        return out;
    }

    /** One REPL iteration: choose an operation, then run it against the given bank. */
    static void runOnce(BankService bank) {
        BANK_OP op = replHelper();
        dispatch(op, bank);
    }

    /** Collects createAccount's fields (customer id, type, initial deposit) and calls the bank. */
    private static void createAccountFlow(BankService bank) {
        long customerId = ConsoleInput.getLongInput("Customer ID: ");
        Account.AccountType type = ConsoleInput.getEnumInput("Account type? ", Account.AccountType.class);
        BigDecimal initialDeposit = ConsoleInput.getNonNegativeMoneyInput("Initial deposit: ");

        try {
            AccountDTO created = bank.createAccount(new CreateAccountRequest(customerId, type, initialDeposit));
            if (created == null) {
                System.out.println("Account was not created.");
            } else {
                System.out.println("Created: " + created);
            }
        } catch (IllegalArgumentException | IllegalStateException | DataAccessException e) {
            System.out.println("Error creating account: " + describe(e));
        }
    }

    /** Collects createCustomer's fields (String name, String email, String phone) and calls the bank */
    private static void createCustomerFlow(BankService bank) {
        String name = ConsoleInput.getInput("Customer Name: ");
        String email = ConsoleInput.getInput("Customer Email: ");
        String phone = ConsoleInput.getInput("Customer Phone: ");

        try {
            CustomerDTO created = bank.createCustomer(new CreateCustomerRequest(name, email, phone));
            if(created == null) {
                System.out.println("Customer was not created.");
            } else {
                System.out.println("Created: " + created);
            }
        } catch (IllegalArgumentException | IllegalStateException | DataAccessException e) {
            System.out.println("Failed to create customer: " + describe(e));
        }
    }

    /** Collects the customer ID to lookup */

    /** Message for the user: the exception's message plus the underlying cause, if it adds anything. */
    static String describe(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        String message = e.getMessage();
        if (root != e && root.getMessage() != null && (message == null || !message.contains(root.getMessage()))) {
            return message + " (cause: " + root.getMessage() + ")";
        }
        return message;
    }

    /** Prompts for the chosen operation's arguments and calls the bank. */
    static void dispatch(BANK_OP op, BankService bank) {
        System.out.println("\n" + op.name());
        // TODO: for each op, prompt via ConsoleInput, call bank, and catch
        //       InsufficientBalanceException / InvalidAccountException to report the error.
        switch (op) {
            case CREATE_ACCOUNT:
                createAccountFlow(bank);
                break;
            case UPDATE_ACCOUNT:
            case READ_ACCOUNT:
            case DELETE_ACCOUNT:
            case TRANSFER_FUNDS:
            case WITHDRAW_FUNDS:
            case DEPOSIT_FUNDS:
            case CREATE_CUSTOMER:
                createCustomerFlow(bank);
                break;
            case UPDATE_CUSTOMER:
            case READ_CUSTOMER:
            case DELETE_CUSTOMER:
            case LIST_CUSTOMERS:   // no matching BankService method yet
                break;
        }
    }

    public static void main(String[] args) {
        bo = new DefaultBankService(DBConnection::getConnection);
        while(true){
            runOnce(bo);
        }
    }
}
