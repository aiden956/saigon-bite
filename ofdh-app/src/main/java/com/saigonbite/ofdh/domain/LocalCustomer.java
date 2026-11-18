package com.saigonbite.ofdh.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Local customer, identified by a Vietnamese mobile number. Author: 523H0009. */
@Entity
@DiscriminatorValue("LOCAL")
public class LocalCustomer extends Customer {
    private String vietnameseMobile;

    protected LocalCustomer() {
    }

    public LocalCustomer(String fullName, String email, String vietnameseMobile) {
        super(fullName, email);
        this.vietnameseMobile = vietnameseMobile;
    }

    @Override
    public CustomerType getCustomerType() { return CustomerType.Local; }
    public String getVietnameseMobile() { return vietnameseMobile; }
}
