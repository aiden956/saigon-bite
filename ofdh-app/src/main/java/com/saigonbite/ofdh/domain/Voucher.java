package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

/** A voucher; at most one per order (FR5, A-04). Author: 523H0009. */
@Entity
public class Voucher {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long voucherId;
    private String code;
    @Enumerated(EnumType.STRING)
    private DiscountType discountType;
    private long discountValue;
    private long maxDiscount;
    private long minSubtotal;
    private LocalDate validFrom;
    private LocalDate validTo;
    private int usageLimit;
    private int usedCount;
    @Enumerated(EnumType.STRING)
    private RecordStatus status = RecordStatus.Active;

    protected Voucher() {
    }

    public Voucher(String code, DiscountType type, long value, long maxDiscount, long minSubtotal, LocalDate from, LocalDate to,
                   int usageLimit) {
        this.code = code;
        this.discountType = type;
        this.discountValue = value;
        this.maxDiscount = maxDiscount;
        this.minSubtotal = minSubtotal;
        this.validFrom = from;
        this.validTo = to;
        this.usageLimit = usageLimit;
    }

    public boolean isValidFor(long subtotal, LocalDate on) {
        return reasonInvalid(subtotal, on) == null;
    }

    /** Null when valid, otherwise the reason shown to the customer. */
    public String reasonInvalid(long subtotal, LocalDate on) {
        if (status != RecordStatus.Active) return "Voucher " + code + " is no longer offered.";
        if (on.isBefore(validFrom) || on.isAfter(validTo)) return "Voucher " + code + " is not valid today.";
        if (usedCount >= usageLimit) return "Voucher " + code + " has been fully used.";
        if (subtotal < minSubtotal) return "Voucher " + code + " needs a food subtotal of at least " + minSubtotal + " VND.";
        return null;
    }

    public long discountFor(long subtotal) {
        long d = discountType == DiscountType.Percent ? subtotal * discountValue / 100 : discountValue;
        return Math.min(Math.min(d, maxDiscount), subtotal);
    }

    /** PC5: one more use. The row is locked FOR UPDATE by the caller, so two orders cannot take the last use. */
    public void recordUse() {
        if (usedCount >= usageLimit) throw new BusinessRuleException("Voucher " + code + " has been fully used.");
        usedCount++;
    }

    public Long getVoucherId() { return voucherId; }
    public String getCode() { return code; }
    public int getUsedCount() { return usedCount; }
    public int getUsageLimit() { return usageLimit; }
}
