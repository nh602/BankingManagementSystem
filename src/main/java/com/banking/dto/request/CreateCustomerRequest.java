package com.banking.dto.request;

import com.banking.dto.validation.CustomerFieldRules;

/** Input for creating a customer. Email and phone are optional. */
public record CreateCustomerRequest(String name, String email, String phone) {
    public CreateCustomerRequest {
        CustomerFieldRules.validate(name, email, phone);
        email = CustomerFieldRules.blankToNull(email);
        phone = CustomerFieldRules.blankToNull(phone);
    }
}
