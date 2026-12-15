package com.banking;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import com.banking.database.connection.DBConnection;
import com.banking.dto.request.CreateAccountRequest;
import com.banking.dto.request.CreateCustomerRequest;
import com.banking.dto.request.DepositRequest;
import com.banking.dto.request.TransferRequest;
import com.banking.dto.request.WithdrawRequest;
import com.banking.dto.response.AccountDTO;
import com.banking.dto.response.CustomerDTO;
import com.banking.exception.DuplicateCustomerException;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account.AccountType;
import com.banking.service.BankService;
import com.banking.service.DefaultBankService;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;

/**
 * Fills the database with demo data by going through {@link BankService}, so balances and the
 * transaction ledger stay consistent and every business rule is respected.
 *
 * <p>Usage: {@code mvn compile exec:java@seed [-Dexec.args="--reset"]}
 * <ul>
 *   <li>{@code --reset}: empties all tables (and restarts their ids) before seeding.</li>
 *   <li>Without it, customers whose email already exists are skipped, so re-running is safe but
 *       only adds activity for customers that were newly created.</li>
 * </ul>
 * Transactions use a fixed random seed, so a reset followed by a seed gives the same activity
 * every time (account numbers themselves are random).
 */
public final class DemoDataSeeder {

    private static final long SEED = 42L;
    private static final int RANDOM_TRANSACTIONS = 40;

    private record Person(String name, String email, String phone) {}

    private static final List<Person> PEOPLE = List.of(
            new Person("Alice Johnson", "alice.johnson@example.com", "555-0101"),
            new Person("Brian Smith", "brian.smith@example.com", "555-0102"),
            new Person("Carla Gomez", "carla.gomez@example.com", "555-0103"),
            new Person("David Chen", "david.chen@example.com", "555-0104"),
            new Person("Emily Davis", "emily.davis@example.com", "555-0105"),
            new Person("Frank Wilson", "frank.wilson@example.com", "555-0106"),
            new Person("Grace Lee", "grace.lee@example.com", "555-0107"),
            new Person("Henry Patel", "henry.patel@example.com", "555-0108"),
            new Person("Isabel Martinez", "isabel.martinez@example.com", "555-0109"),
            new Person("Jamal Brown", "jamal.brown@example.com", "555-0110"));

    private DemoDataSeeder() {}

    public static void main(String[] args) {
        boolean reset = List.of(args).contains("--reset");
        int exitCode = 0;
        try {
            if (reset) {
                reset();
            }
            seed(new DefaultBankService(DBConnection::getConnection));
        } catch (SQLException | RuntimeException e) {
            System.out.println("Seeding failed: " + e.getMessage());
            e.printStackTrace();
            exitCode = 1;
        } finally {
            AbandonedConnectionCleanupThread.uncheckedShutdown();
        }
        System.exit(exitCode);
    }

    /** Empties every table, children first, and restarts auto-increment ids. */
    static void reset() throws SQLException {
        try (Connection connection = DBConnection.getConnection();
                Statement statement = connection.createStatement()) {
            statement.execute("SET FOREIGN_KEY_CHECKS = 0");
            try {
                statement.execute("TRUNCATE TABLE account_transaction");
                statement.execute("TRUNCATE TABLE account");
                statement.execute("TRUNCATE TABLE customer");
            } finally {
                statement.execute("SET FOREIGN_KEY_CHECKS = 1");
            }
        }
        System.out.println("Existing data cleared.");
    }

    static void seed(BankService bank) {
        Random random = new Random(SEED);

        Set<String> existingEmails = bank.listCustomers().stream()
                .map(CustomerDTO::email)
                .collect(Collectors.toSet());

        List<AccountDTO> accounts = new ArrayList<>();
        int customersCreated = 0;
        for (Person person : PEOPLE) {
            if (existingEmails.contains(person.email())) {
                continue;
            }
            CustomerDTO customer;
            try {
                customer = bank.createCustomer(
                        new CreateCustomerRequest(person.name(), person.email(), person.phone()));
            } catch (DuplicateCustomerException e) {
                continue;
            }
            customersCreated++;

            // Everyone gets a savings account; roughly half also get a current account.
            accounts.add(bank.createAccount(new CreateAccountRequest(
                    customer.id(), AccountType.SAVINGS, money(random, 500, 15000))));
            if (random.nextBoolean()) {
                accounts.add(bank.createAccount(new CreateAccountRequest(
                        customer.id(), AccountType.CURRENT, money(random, 200, 8000))));
            }
        }

        int done = 0;
        int skipped = 0;
        if (accounts.size() >= 2) {
            for (int i = 0; i < RANDOM_TRANSACTIONS; i++) {
                try {
                    randomTransaction(bank, random, accounts);
                    done++;
                } catch (InsufficientBalanceException | InvalidAccountException e) {
                    skipped++;
                }
            }
        }

        System.out.printf("Seeded %d customers, %d accounts, %d transactions (%d skipped).%n",
                customersCreated, accounts.size(), done, skipped);
        System.out.println("Account numbers:");
        for (AccountDTO account : bank.listAccounts()) {
            if (accounts.stream().anyMatch(a -> a.accountNumber() == account.accountNumber())) {
                System.out.printf("  %d  customer %d  %-7s  balance %s%n", account.accountNumber(),
                        account.customerId(), account.accountType(), account.balance());
            }
        }
    }

    private static void randomTransaction(BankService bank, Random random, List<AccountDTO> accounts)
            throws InsufficientBalanceException, InvalidAccountException {
        AccountDTO from = accounts.get(random.nextInt(accounts.size()));
        switch (random.nextInt(3)) {
            case 0 -> bank.deposit(new DepositRequest(from.accountNumber(), money(random, 20, 2000)));
            case 1 -> bank.withdraw(new WithdrawRequest(from.accountNumber(), money(random, 10, 800)));
            default -> {
                AccountDTO to;
                do {
                    to = accounts.get(random.nextInt(accounts.size()));
                } while (to.accountNumber() == from.accountNumber());
                bank.transfer(new TransferRequest(from.accountNumber(), to.accountNumber(),
                        money(random, 10, 1000)));
            }
        }
    }

    /** A random amount between {@code min} and {@code max} dollars, with cents. */
    private static BigDecimal money(Random random, int min, int max) {
        long cents = min * 100L + random.nextLong((max - min) * 100L + 1);
        return BigDecimal.valueOf(cents, 2);
    }
}
