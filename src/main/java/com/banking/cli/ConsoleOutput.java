package com.banking.cli;

import java.util.List;

import com.banking.dto.response.AccountDTO;
import com.banking.dto.response.CustomerDTO;
import com.banking.dto.response.TransactionDTO;

/**
 * Console output helpers. Everything the program reports back (results, records, errors) is indented
 * so it stands out from prompts, and DTOs are rendered as labelled fields rather than raw objects.
 */
public final class ConsoleOutput {
    private ConsoleOutput() {}

    private static final String INDENT = "    ";
    private static final String FIELD_INDENT = "  ";

    /** Prints the text indented, one indent per line. */
    public static void println(String text) {
        for (String line : text.split("\\R", -1)) {
            System.out.println(line.isEmpty() ? line : INDENT + line);
        }
    }

    /** Prints each record with a blank line between records. */
    public static void printAll(List<String> records) {
        for (int i = 0; i < records.size(); i++) {
            if (i > 0) {
                System.out.println();
            }
            println(records.get(i));
        }
    }

    public static String account(String title, AccountDTO a) {
        return record(title,
            "Account number", String.valueOf(a.accountNumber()),
            "Customer ID", String.valueOf(a.customerId()),
            "Type", String.valueOf(a.accountType()),
            "Balance", a.balance().toPlainString(),
            "Opened", String.valueOf(a.createdAt()));
    }

    public static String customer(String title, CustomerDTO c) {
        return record(title,
            "Customer ID", String.valueOf(c.id()),
            "Name", c.name(),
            "Email", c.email(),
            "Phone", c.phone());
    }

    public static String transaction(String title, TransactionDTO t) {
        return record(title,
            "Type", String.valueOf(t.transactionType()),
            "Amount", t.amount().toPlainString(),
            "Reference", String.valueOf(t.transactionReference()),
            "Date", String.valueOf(t.createdAt()));
    }

    /** A title line followed by "label: value" lines with the values aligned. */
    private static String record(String title, String... labelsAndValues) {
        int width = 0;
        for (int i = 0; i < labelsAndValues.length; i += 2) {
            width = Math.max(width, labelsAndValues[i].length());
        }
        StringBuilder sb = new StringBuilder(title);
        for (int i = 0; i < labelsAndValues.length; i += 2) {
            sb.append(System.lineSeparator()).append(FIELD_INDENT)
                .append(String.format("%-" + (width + 1) + "s", labelsAndValues[i] + ":"))
                .append(' ').append(labelsAndValues[i + 1]);
        }
        return sb.toString();
    }
}
