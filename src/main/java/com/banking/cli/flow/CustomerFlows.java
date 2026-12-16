package com.banking.cli.flow;

import com.banking.cli.ConsoleInput;
import com.banking.cli.ConsoleOutput;
import com.banking.cli.ErrorReporter;
import com.banking.dto.request.CreateCustomerRequest;
import com.banking.dto.request.UpdateCustomerRequest;
import com.banking.dto.response.CustomerDTO;
import com.banking.dto.validation.CustomerFieldRules;

import com.banking.service.BankService;

import java.util.List;

public final class CustomerFlows {
    private final BankService bank;

    public CustomerFlows(BankService bank) {
        this.bank = bank;
    }

    public void create() {
        ErrorReporter.run(() -> {
            String name = ConsoleInput.getValidatedInput("Customer Name: ", CustomerFieldRules::validateName);
            String email = ConsoleInput.getValidatedInput("Customer Email: ", CustomerFieldRules::validateEmail);
            String phone = ConsoleInput.getValidatedInput("Customer Phone: ", CustomerFieldRules::validatePhone);
            CustomerDTO customer = bank.createCustomer(new CreateCustomerRequest(name, email, phone));
            ConsoleOutput.println(ConsoleOutput.customer("Customer created", customer));
        });
    }

    public void read() {
        ErrorReporter.run(() -> {
            long id = ConsoleInput.getLongInput("Customer ID: ");
            ConsoleOutput.println(ConsoleOutput.customer("Customer details", bank.getCustomerDetails(id)));
        });
    }

    public void update() {
        ErrorReporter.run(() -> {
            long id = ConsoleInput.getLongInput("Customer ID: ");
            String name = ConsoleInput.getValidatedInput("Customer Name: ", CustomerFieldRules::validateName);
            String email = ConsoleInput.getValidatedInput("Customer Email: ", CustomerFieldRules::validateEmail);
            String phone = ConsoleInput.getValidatedInput("Customer Phone: ", CustomerFieldRules::validatePhone);
            CustomerDTO customer = bank.updateCustomer(new UpdateCustomerRequest(id, name, email, phone));
            ConsoleOutput.println(ConsoleOutput.customer("Customer updated", customer));
        });
    }

    public void delete() {
        ErrorReporter.run(() -> {
            long id = ConsoleInput.getLongInput("Customer ID: ");
            bank.deleteCustomer(id);
            ConsoleOutput.println("Deleted customer " + id + ".");
        });
    }

    public void list() {
        ErrorReporter.run(() -> {
            List<CustomerDTO> customers = bank.listCustomers();
            if (customers.isEmpty()) {
                ConsoleOutput.println("No customers found.");
            } else {
                ConsoleOutput.printAll(customers.stream().map(c -> ConsoleOutput.customer("Customer", c)).toList());
            }
        });
    }
}
