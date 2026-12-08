package com.banking.cli;

import java.math.BigDecimal;

import java.util.List;

import com.banking.dto.DepositRequest;
import com.banking.dto.TransactionDTO;
import com.banking.dto.TransferRequest;
import com.banking.dto.WithdrawRequest;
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
            System.out.println("Deposited " + amount + " into account " + number + ".");
        });
    }

    public void withdraw() {
        ErrorReporter.run(() -> {
            long number = ConsoleInput.getLongInput("Account number: ");
            BigDecimal amount = ConsoleInput.getPositiveMoneyInput("Amount: ");
            bank.withdraw(new WithdrawRequest(number, amount));
            System.out.println("Withdrew " + amount + " from account " + number + ".");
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
            System.out.println("No transactions found.");
            return;
        }
        for (TransactionDTO t : entries) {
            System.out.println(t.createdAt() + " " + t.transactionType() + " " + t.amount()
                + " ref " + t.transactionReference());
        }
    }

    public void transfer() {
        ErrorReporter.run(() -> {
            long from = ConsoleInput.getLongInput("From account number: ");
            long to = ConsoleInput.getLongInput("To account number: ");
            BigDecimal amount = ConsoleInput.getPositiveMoneyInput("Amount: ");
            bank.transfer(new TransferRequest(from, to, amount));
            System.out.println("Transferred " + amount + " from account " + from + " to account " + to + ".");
        });
    }
}
