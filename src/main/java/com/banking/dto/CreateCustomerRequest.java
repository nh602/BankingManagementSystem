package com.banking.dto;

/** Input for creating a customer. Email and phone are optional. */
public record CreateCustomerRequest(String name, String email, String phone) {
    public CreateCustomerRequest {
        CustomerFieldRules.validate(name, email, phone);
    }
}
