package com.banking.cli;

import com.banking.cli.flow.AccountFlows;
import com.banking.cli.flow.CustomerFlows;
import com.banking.cli.flow.FundsFlows;

import java.util.List;

import com.banking.service.BankService;

/** Builds the console menus around the bank's operation flows. */
public final class MainMenu {
    private MainMenu() {}

    public static Menu create(BankService bank) {
        AccountFlows accounts = new AccountFlows(bank);
        FundsFlows funds = new FundsFlows(bank);
        CustomerFlows customers = new CustomerFlows(bank);

        Menu accountMenu = new Menu(List.of(
            new Menu.Entry("CREATE Account", accounts::create),
            new Menu.Entry("UPDATE Account", accounts::update),
            new Menu.Entry("READ Account", accounts::read),
            new Menu.Entry("DELETE Account", accounts::delete),
            new Menu.Entry("LIST Accounts", accounts::list)
        ), "Go back");

        Menu fundsMenu = new Menu(List.of(
            new Menu.Entry("TRANSFER Funds", funds::transfer),
            new Menu.Entry("WITHDRAW Funds", funds::withdraw),
            new Menu.Entry("DEPOSIT Funds", funds::deposit),
            new Menu.Entry("LIST Transactions", funds::listTransactions),
            new Menu.Entry("LIST All Transactions", funds::listAllTransactions)
        ), "Go back");

        Menu customerMenu = new Menu(List.of(
            new Menu.Entry("CREATE Customer", customers::create),
            new Menu.Entry("UPDATE Customer", customers::update),
            new Menu.Entry("READ Customer", customers::read),
            new Menu.Entry("DELETE Customer", customers::delete),
            new Menu.Entry("LIST Customers", customers::list)
        ), "Go back");

        return new Menu(List.of(
            new Menu.Entry("Account Ops", accountMenu::runOnce),
            new Menu.Entry("Manage Funds", fundsMenu::runOnce),
            new Menu.Entry("Customer Ops", customerMenu::runOnce)
        ), "Exit");
    }
}
