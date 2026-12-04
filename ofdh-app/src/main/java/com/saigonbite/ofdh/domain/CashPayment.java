package com.saigonbite.ofdh.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.LocalDateTime;

/** Cash on delivery: Due until the shipper records the cash (UC2 PC3). Author: 523H0009. */
@Entity
@DiscriminatorValue("CASH")
public class CashPayment extends Payment {
    private Long collectedAmount;
    private LocalDateTime collectedAt;
    private String discrepancyNote;

    protected CashPayment() {
    }

    private CashPayment(long amount) {
        super(amount, PaymentStatus.Due);
    }

    public static CashPayment due(long amount) {
        return new CashPayment(amount);
    }

    /** Records the cash; returns true when it equals the amount due (Collected), false for a Discrepancy. */
    public boolean recordCollection(long cash, LocalDateTime at) {
        if (status != PaymentStatus.Due) throw new BusinessRuleException("The cash for this order is already recorded.");
        if (cash < 0) throw new BusinessRuleException("The cash amount cannot be negative.");
        collectedAmount = cash;
        collectedAt = at;
        if (cash == getAmount()) {
            status = PaymentStatus.Collected;
            return true;
        }
        status = PaymentStatus.Discrepancy;
        discrepancyNote = "Collected " + cash + " VND, due " + getAmount() + " VND";
        return false;
    }

    /** S3: office staff settle a recorded COD discrepancy once reconciled with the shipper. */
    public void settleDiscrepancy(String resolutionNote) {
        if (status != PaymentStatus.Discrepancy) {
            throw new BusinessRuleException("Only a COD discrepancy can be settled.");
        }
        status = PaymentStatus.Collected;
        collectedAmount = getAmount();
        discrepancyNote = (discrepancyNote != null ? discrepancyNote + " · " : "") + "Settled: " + resolutionNote.trim();
    }

    @Override
    public PaymentMethod getMethod() { return PaymentMethod.Cash; }
    public Long getCollectedAmount() { return collectedAmount; }
    public LocalDateTime getCollectedAt() { return collectedAt; }
    public String getDiscrepancyNote() { return discrepancyNote; }
}
