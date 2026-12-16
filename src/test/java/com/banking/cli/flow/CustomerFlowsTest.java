package com.banking.cli.flow;

import com.banking.cli.ConsoleInput;
import com.banking.dto.request.CreateCustomerRequest;
import com.banking.dto.request.UpdateCustomerRequest;
import com.banking.dto.response.CustomerDTO;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.Scanner;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banking.exception.DuplicateCustomerException;
import com.banking.exception.InvalidCustomerException;
import com.banking.service.BankService;

@ExtendWith(MockitoExtension.class)
class CustomerFlowsTest {
    @Mock BankService bank;

    private final PrintStream originalOut = System.out;
    private ByteArrayOutputStream out;
    private CustomerFlows flows;

    @BeforeEach
    void setUp() {
        out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out));
        flows = new CustomerFlows(bank);
    }

    @AfterEach
    void restore() {
        System.setOut(originalOut);
        ConsoleInput.setScanner(new Scanner(System.in));
    }

    private static void script(String input) {
        ConsoleInput.setScanner(new Scanner(input));
    }

    @Test
    void create_callsBankWithParsedInput() {
        script("Ada\nada@x.com\n555\n");
        CustomerDTO customer = new CustomerDTO(5L, "Ada", "ada@x.com", "555");
        when(bank.createCustomer(any())).thenReturn(customer);

        flows.create();

        verify(bank).createCustomer(new CreateCustomerRequest("Ada", "ada@x.com", "555"));
        assertEquals("Customer Name: Customer Email: Customer Phone: " + String.join(System.lineSeparator(),
            "    Customer created",
            "      Customer ID: 5",
            "      Name:        Ada",
            "      Email:       ada@x.com",
            "      Phone:       555") + System.lineSeparator(), out.toString());
    }

    @Test
    void create_invalidFieldsAreRepromptedOneAtATime() {
        script("\nAda\nnot-an-email\nada@x.com\n123456789012345678901\n555\n");
        CustomerDTO customer = new CustomerDTO(5L, "Ada", "ada@x.com", "555");
        when(bank.createCustomer(any())).thenReturn(customer);

        flows.create();

        assertTrue(out.toString().contains("Customer name is required."));
        assertTrue(out.toString().contains("'not-an-email' is not a valid email address"));
        assertTrue(out.toString().contains("Phone must be 20 characters or fewer"));
        verify(bank).createCustomer(new CreateCustomerRequest("Ada", "ada@x.com", "555"));
    }

    @Test
    void create_duplicateEmail_printsErrorAndContinues() {
        script("Ada\nada@x.com\n555\n");
        when(bank.createCustomer(any())).thenThrow(new DuplicateCustomerException(
            "A customer with email 'ada@x.com' already exists.", null));

        assertDoesNotThrow(flows::create);

        assertTrue(out.toString().contains("Error: A customer with email 'ada@x.com' already exists."));
    }

    @Test
    void create_blankEmailAndPhone_sendsNullFields() {
        script("Ada\n\n\n");
        when(bank.createCustomer(any())).thenReturn(new CustomerDTO(5L, "Ada", null, null));

        flows.create();

        ArgumentCaptor<CreateCustomerRequest> captor = ArgumentCaptor.forClass(CreateCustomerRequest.class);
        verify(bank).createCustomer(captor.capture());
        assertEquals("Ada", captor.getValue().name());
        assertNull(captor.getValue().email());
        assertNull(captor.getValue().phone());
    }

    @Test
    void read_printsCustomer() {
        script("5\n");
        CustomerDTO customer = new CustomerDTO(5L, "Ada", "ada@x.com", "555");
        when(bank.getCustomerDetails(5L)).thenReturn(customer);

        flows.read();

        assertEquals("Customer ID: " + String.join(System.lineSeparator(),
            "    Customer details",
            "      Customer ID: 5",
            "      Name:        Ada",
            "      Email:       ada@x.com",
            "      Phone:       555") + System.lineSeparator(), out.toString());
    }

    @Test
    void read_unknownCustomer_printsErrorMessage() {
        script("5\n");
        when(bank.getCustomerDetails(5L)).thenThrow(InvalidCustomerException.noSuchCustomer(5L));

        assertDoesNotThrow(flows::read);

        assertTrue(out.toString().contains("Error: No customer exists with id 5."));
    }

    @Test
    void update_callsBankWithAllFields() {
        script("5\nAda L\nada@x.com\n555\n");
        CustomerDTO customer = new CustomerDTO(5L, "Ada L", "ada@x.com", "555");
        when(bank.updateCustomer(any())).thenReturn(customer);

        flows.update();

        verify(bank).updateCustomer(new UpdateCustomerRequest(5L, "Ada L", "ada@x.com", "555"));
        assertEquals("Customer ID: Customer Name: Customer Email: Customer Phone: " + String.join(System.lineSeparator(),
            "    Customer updated",
            "      Customer ID: 5",
            "      Name:        Ada L",
            "      Email:       ada@x.com",
            "      Phone:       555") + System.lineSeparator(), out.toString());
    }

    @Test
    void update_unknownCustomer_printsError() {
        script("5\nAda L\nada@x.com\n555\n");
        when(bank.updateCustomer(any())).thenThrow(InvalidCustomerException.noSuchCustomer(5L));

        assertDoesNotThrow(flows::update);

        assertTrue(out.toString().contains("Error: No customer exists with id 5."));
    }

    @Test
    void delete_callsBankDeleteCustomer() {
        script("5\n");

        flows.delete();

        verify(bank).deleteCustomer(5L);
        assertEquals("Customer ID:     Deleted customer 5." + System.lineSeparator(), out.toString());
    }

    @Test
    void delete_customerWithAccounts_printsGuidance() {
        script("5\n");
        doThrow(new InvalidCustomerException("Customer 5 still has accounts; delete them first."))
            .when(bank).deleteCustomer(5L);

        assertDoesNotThrow(flows::delete);

        assertEquals("Customer ID:     Error: Customer 5 still has accounts; delete them first."
            + System.lineSeparator(), out.toString());
    }

    @Test
    void list_printsEveryCustomer() {
        CustomerDTO ada = new CustomerDTO(5L, "Ada", "ada@x.com", "555");
        CustomerDTO grace = new CustomerDTO(6L, "Grace", "grace@x.com", "556");
        when(bank.listCustomers()).thenReturn(List.of(ada, grace));

        flows.list();

        verify(bank).listCustomers();
        assertEquals(String.join(System.lineSeparator(),
            "    Customer",
            "      Customer ID: 5",
            "      Name:        Ada",
            "      Email:       ada@x.com",
            "      Phone:       555",
            "",
            "    Customer",
            "      Customer ID: 6",
            "      Name:        Grace",
            "      Email:       grace@x.com",
            "      Phone:       556") + System.lineSeparator(), out.toString());
    }

    @Test
    void list_empty_printsNoCustomersFound() {
        when(bank.listCustomers()).thenReturn(List.of());

        flows.list();

        verify(bank).listCustomers();
        assertEquals("    No customers found." + System.lineSeparator(), out.toString());
    }
}
