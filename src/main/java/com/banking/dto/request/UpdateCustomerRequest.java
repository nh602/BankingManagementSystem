package com.banking.dto.request;

import com.banking.dto.validation.CustomerFieldRules;

/** Input for updating a customer; same field rules as {@link CreateCustomerRequest}. */
public record UpdateCustomerRequest(long customerId, String name, String email, String phone) {
    public UpdateCustomerRequest {
        CustomerFieldRules.validate(name, email, phone);
        email = CustomerFieldRules.blankToNull(email);
        phone = CustomerFieldRules.blankToNull(phone);
    }
}
