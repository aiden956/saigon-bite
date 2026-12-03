package com.saigonbite.ofdh.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Staff member; admin, manager and office staff are plain staff members with a role. Author: 523H0009. */
@Entity
@DiscriminatorValue("STAFF")
public class StaffMember extends UserAccount {
    @Enumerated(EnumType.STRING)
    private StaffRole staffRole;

    protected StaffMember() {
    }

    public StaffMember(String fullName, String email, String passwordHash, StaffRole staffRole) {
        super(fullName, email, passwordHash);
        this.staffRole = staffRole;
    }

    public StaffRole getStaffRole() { return staffRole; }

    @Override
    public String roleName() { return staffRole.name(); }
}
