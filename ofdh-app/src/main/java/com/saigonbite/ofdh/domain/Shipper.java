package com.saigonbite.ofdh.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Shipper (UC2). Shippers are not tied to a hub (A-18). Author: 523H0009. */
@Entity
@DiscriminatorValue("SHIPPER")
public class Shipper extends StaffMember {
    private String vehiclePlate;

    protected Shipper() {
    }

    public Shipper(String fullName, String email, String passwordHash, String vehiclePlate) {
        super(fullName, email, passwordHash, StaffRole.Shipper);
        this.vehiclePlate = vehiclePlate;
    }

    public String getVehiclePlate() { return vehiclePlate; }
    public void updateVehiclePlate(String vehiclePlate) { this.vehiclePlate = vehiclePlate; }
}
