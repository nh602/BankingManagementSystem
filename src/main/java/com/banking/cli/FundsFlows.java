package com.banking.cli;

import java.math.BigDecimal;

import com.banking.dto.DepositRequest;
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
