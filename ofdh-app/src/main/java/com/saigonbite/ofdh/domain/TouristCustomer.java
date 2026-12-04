package com.saigonbite.ofdh.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Tourist customer, identified by passport number and e-mail. Author: 523H0009. */
@Entity
@DiscriminatorValue("TOURIST")
public class TouristCustomer extends Customer {
    private String passportNumber;
    private String nationality;

    protected TouristCustomer() {
    }

    public TouristCustomer(String fullName, String email, String passwordHash, String passportNumber, String nationality) {
        super(fullName, email, passwordHash);
        this.passportNumber = passportNumber;
        this.nationality = nationality;
    }

    @Override
    public CustomerType getCustomerType() { return CustomerType.Tourist; }
    public String getNationality() { return nationality; }
    public void updateNationality(String nationality) { this.nationality = nationality; }
}
