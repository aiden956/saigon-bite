package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;

/**
 * Root of the account generalisation (domain model 2.1.7). Mapped to the single table user_account with the
 * discriminator account_type (section 4.3.1). Author: 523H0009.
 */
@Entity
@Table(name = "user_account")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "account_type", length = 10)
public abstract class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long accountId;
    private String fullName;
    private String email;
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    private RecordStatus status = RecordStatus.Active;

    protected UserAccount() {
    }

    /**
     * NFR3: only a BCrypt hash is ever stored; the plain password never reaches the domain. The hash is made by the
     * PasswordEncoder bean before the account is created.
     */
    protected UserAccount(String fullName, String email, String passwordHash) {
        if (passwordHash == null || !passwordHash.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$")) {
            throw new IllegalArgumentException("passwordHash must be a BCrypt hash");
        }
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public boolean isActive() {
        return status == RecordStatus.Active;
    }

    public void updateName(String fullName) {
        this.fullName = fullName;
    }

    public void updatePasswordHash(String passwordHash) {
        if (passwordHash == null || !passwordHash.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$")) {
            throw new IllegalArgumentException("passwordHash must be a BCrypt hash");
        }
        this.passwordHash = passwordHash;
    }

    public void archive() { this.status = RecordStatus.Archived; }
    public void activate() { this.status = RecordStatus.Active; }

    /** Role name used by the sign-in session and the role check (NFR2). */
    public abstract String roleName();

    public Long getAccountId() { return accountId; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public RecordStatus getStatus() { return status; }
    public String getPasswordHash() { return passwordHash; }

    /** Never print the hash (NFR3). */
    @Override
    public String toString() {
        return getClass().getSimpleName() + "[" + accountId + ", " + email + "]";
    }
}
