package com.banking.cli.flow;

import com.banking.cli.ConsoleInput;
import com.banking.cli.ConsoleOutput;
import com.banking.cli.ErrorReporter;
import com.banking.dto.request.DepositRequest;
import com.banking.dto.request.TransferRequest;
import com.banking.dto.request.WithdrawRequest;
import com.banking.dto.response.TransactionDTO;

import java.math.BigDecimal;

import java.util.List;

import com.banking.service.BankService;

public final class FundsFlows {
    private final BankService bank;

    public FundsFlows(BankService bank) {
        this.bank = bank;
    }

    public void deposit() {
        ErrorReporter.run(() -> {
            long number = ConsoleInput.getLongInput("Account number: ");
            BigDecimal amount = ConsoleInput.getPositiveMoneyInput("Amount: ");
            bank.deposit(new DepositRequest(number, amount));
            ConsoleOutput.println("Deposited " + amount + " into account " + number + ".");
        });
    }

    public void withdraw() {
        ErrorReporter.run(() -> {
            long number = ConsoleInput.getLongInput("Account number: ");
            BigDecimal amount = ConsoleInput.getPositiveMoneyInput("Amount: ");
            bank.withdraw(new WithdrawRequest(number, amount));
            ConsoleOutput.println("Withdrew " + amount + " from account " + number + ".");
        });
    }

    public void listTransactions() {
        ErrorReporter.run(() -> {
            long number = ConsoleInput.getLongInput("Account number: ");
            printTransactions(bank.listTransactions(number));
        });
    }

    public void listAllTransactions() {
        ErrorReporter.run(() -> printTransactions(bank.listAllTransactions()));
    }

    private static void printTransactions(List<TransactionDTO> entries) {
        if (entries.isEmpty()) {
            ConsoleOutput.println("No transactions found.");
            return;
        }
        ConsoleOutput.printAll(entries.stream().map(t -> ConsoleOutput.transaction("Transaction", t)).toList());
    }

    public void transfer() {
        ErrorReporter.run(() -> {
            long from = ConsoleInput.getLongInput("From account number: ");
            long to = ConsoleInput.getLongInput("To account number: ");
            BigDecimal amount = ConsoleInput.getPositiveMoneyInput("Amount: ");
            bank.transfer(new TransferRequest(from, to, amount));
            ConsoleOutput.println("Transferred " + amount + " from account " + from + " to account " + to + ".");
        });
    }
}
