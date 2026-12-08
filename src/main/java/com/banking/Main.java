package com.banking;

import java.util.NoSuchElementException;

import com.banking.cli.MainMenu;
import com.banking.cli.Menu;
import com.banking.database.DBConnection;
import com.banking.service.DefaultBankService;

public class Main {
    public static void main(String[] args) {
        run(MainMenu.create(new DefaultBankService(DBConnection::getConnection)));
    }

    static void run(Menu topLevel) {
        try {
            while (topLevel.runOnce()) {
                // Return to the top menu after each operation or submenu back choice.
            }
        } catch (NoSuchElementException e) {
            System.out.println("Input closed. Goodbye.");
        }
    }
}
