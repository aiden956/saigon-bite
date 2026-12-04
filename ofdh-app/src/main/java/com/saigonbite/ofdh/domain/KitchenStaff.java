package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;

/** Kitchen staff member who works at one hub (S1). Author: 523H0009. */
@Entity
@DiscriminatorValue("KITCHEN")
public class KitchenStaff extends StaffMember {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hub_id")
    private Hub hub;

    protected KitchenStaff() {
    }

    public KitchenStaff(String fullName, String email, String passwordHash, Hub hub) {
        super(fullName, email, passwordHash, StaffRole.Kitchen);
        this.hub = hub;
    }

    public Hub getHub() { return hub; }
    public void assignHub(Hub hub) { this.hub = hub; }
}
