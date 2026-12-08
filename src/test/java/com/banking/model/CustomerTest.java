package com.banking.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

/** Customer is an immutable record: accessors, value equality, no setters. */
class CustomerTest {

    private static Customer ada() {
        return new Customer(5L, "Ada", "ada@x.com", "555");
    }

    @Test
    void accessors_returnConstructorValues() {
        Customer c = ada();

        assertEquals(5L, c.id());
        assertEquals("Ada", c.name());
        assertEquals("ada@x.com", c.email());
        assertEquals("555", c.phone());
    }

    @Test
    void equals_allFieldsMatch_areEqual() {
        assertEquals(ada(), ada());
    }

    @Test
    void equals_anyFieldDiffers_notEqual() {
        assertNotEquals(ada(), new Customer(6L, "Ada", "ada@x.com", "555"));
        assertNotEquals(ada(), new Customer(5L, "Bob", "ada@x.com", "555"));
        assertNotEquals(ada(), new Customer(5L, "Ada", "b@x.com", "555"));
        assertNotEquals(ada(), new Customer(5L, "Ada", "ada@x.com", "556"));
    }

    @Test
    void hashCode_equalCustomers_haveSameHashCode() {
        assertEquals(ada().hashCode(), ada().hashCode());
    }

    @Test
    void optionalFields_mayBeNull() {
        Customer c = new Customer(1L, "Ada", null, null);

        assertEquals(new Customer(1L, "Ada", null, null), c);
    }
}
