package com.saigonbite.ofdh.domain;

import jakarta.persistence.Entity;

/** Abstract customer (local or tourist). Author: 523H0009. */
@Entity
public abstract class Customer extends UserAccount {
    protected Customer() {
    }

    protected Customer(String fullName, String email, String passwordHash) {
        super(fullName, email, passwordHash);
    }

    public abstract CustomerType getCustomerType();

    /** A-06: cash for everyone, a local wallet for locals and an international card for tourists. */
    public boolean mayPayWith(PaymentMethod method) {
        return method == PaymentMethod.Cash
                || (method == PaymentMethod.Wallet && getCustomerType() == CustomerType.Local)
                || (method == PaymentMethod.Card && getCustomerType() == CustomerType.Tourist);
    }

    @Override
    public String roleName() { return "Customer"; }
}
