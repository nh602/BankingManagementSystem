package com.banking.cli.flow;

import com.banking.cli.ConsoleInput;
import com.banking.cli.ConsoleOutput;
import com.banking.cli.ErrorReporter;
import com.banking.dto.request.CreateAccountRequest;
import com.banking.dto.request.UpdateAccountBalanceRequest;
import com.banking.dto.response.AccountDTO;

import java.math.BigDecimal;
import java.util.List;

import com.banking.model.Account;
import com.banking.service.BankService;

/** Console prompts and output for account operations. */
public final class AccountFlows {
    private final BankService bank;

    public AccountFlows(BankService bank) {
        this.bank = bank;
    }

    public void create() {
        ErrorReporter.run(() -> {
            long customerId = ConsoleInput.getLongInput("Customer ID: ");
            Account.AccountType type = ConsoleInput.getEnumInput("Account type? ", Account.AccountType.class);
            BigDecimal deposit = ConsoleInput.getNonNegativeMoneyInput("Initial deposit: ");
            AccountDTO account = bank.createAccount(new CreateAccountRequest(customerId, type, deposit));
            ConsoleOutput.println(ConsoleOutput.account("Account created", account));
        });
    }

    public void read() {
        ErrorReporter.run(() -> {
            long accountNumber = ConsoleInput.getLongInput("Account number: ");
            ConsoleOutput.println(ConsoleOutput.account("Account details", bank.getAccountDetails(accountNumber)));
        });
    }

    public void update() {
        ErrorReporter.run(() -> {
            long accountNumber = ConsoleInput.getLongInput("Account number: ");
            BigDecimal balance = ConsoleInput.getNonNegativeMoneyInput("New balance: ");
            AccountDTO account = bank.updateAccount(new UpdateAccountBalanceRequest(accountNumber, balance));
            ConsoleOutput.println(ConsoleOutput.account("Account updated", account));
        });
    }

    public void delete() {
        ErrorReporter.run(() -> {
            long accountNumber = ConsoleInput.getLongInput("Account number: ");
            bank.deleteAccount(accountNumber);
            ConsoleOutput.println("Deleted account " + accountNumber + ".");
        });
    }

    public void list() {
        ErrorReporter.run(() -> {
            List<AccountDTO> accounts = bank.listAccounts();
            if (accounts.isEmpty()) {
                ConsoleOutput.println("No accounts found.");
            } else {
                ConsoleOutput.printAll(accounts.stream().map(a -> ConsoleOutput.account("Account", a)).toList());
            }
        });
    }
}
