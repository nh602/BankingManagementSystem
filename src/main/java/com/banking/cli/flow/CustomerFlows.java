package com.banking.cli.flow;

import com.banking.cli.ConsoleInput;
import com.banking.cli.ErrorReporter;
import com.banking.dto.request.CreateCustomerRequest;
import com.banking.dto.request.UpdateCustomerRequest;
import com.banking.dto.response.CustomerDTO;

import com.banking.service.BankService;

import java.util.List;

public final class CustomerFlows {
    private final BankService bank;

    public CustomerFlows(BankService bank) {
        this.bank = bank;
    }

    public void create() {
        ErrorReporter.run(() -> {
            String name = ConsoleInput.getInput("Customer Name: ");
            String email = ConsoleInput.getInput("Customer Email: ");
            String phone = ConsoleInput.getInput("Customer Phone: ");
            CustomerDTO customer = bank.createCustomer(new CreateCustomerRequest(name, email, phone));
            System.out.println("Created: " + customer);
        });
    }

    public void read() {
        ErrorReporter.run(() -> {
            long id = ConsoleInput.getLongInput("Customer ID: ");
            System.out.println(bank.getCustomerDetails(id));
        });
    }

    public void update() {
        ErrorReporter.run(() -> {
            long id = ConsoleInput.getLongInput("Customer ID: ");
            String name = ConsoleInput.getInput("Customer Name: ");
            String email = ConsoleInput.getInput("Customer Email: ");
            String phone = ConsoleInput.getInput("Customer Phone: ");
            CustomerDTO customer = bank.updateCustomer(new UpdateCustomerRequest(id, name, email, phone));
            System.out.println("Updated: " + customer);
        });
    }

    public void delete() {
        ErrorReporter.run(() -> {
            long id = ConsoleInput.getLongInput("Customer ID: ");
            bank.deleteCustomer(id);
            System.out.println("Deleted customer " + id + ".");
        });
    }

    public void list() {
        ErrorReporter.run(() -> {
            List<CustomerDTO> customers = bank.listCustomers();
            if (customers.isEmpty()) {
                System.out.println("No customers found.");
            } else {
                customers.forEach(System.out::println);
            }
        });
    }
}
