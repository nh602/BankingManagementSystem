package com.banking.dto;

/** Customer data as exposed by {@link com.banking.service.BankService}. */
public record CustomerDTO(long id, String name, String email, String phone) {
}
