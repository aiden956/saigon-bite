package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** A complaint or office review about an order. UC2 opens system reviews; S3 raises and decides them. Author: 523H0009. */
@Entity
public class Complaint {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long complaintId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;
    @Enumerated(EnumType.STRING)
    private ComplaintType complaintType;
    @Enumerated(EnumType.STRING)
    private RaisedBy raisedBy;
    private String description;
    @Enumerated(EnumType.STRING)
    private ComplaintStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime decidedAt;
    private String decisionReason;
    private Long decidedBy;

    protected Complaint() {
    }

    /** UC2 PC3, PC5: an office review opened by the system. */
    public static Complaint system(Order o, ComplaintType t, String description, LocalDateTime now) {
        Complaint c = new Complaint();
        c.order = o;
        c.complaintType = t;
        c.raisedBy = RaisedBy.System;
        c.description = description;
        c.status = ComplaintStatus.Open;
        c.createdAt = now;
        return c;
    }

    /** S3 (FR22): a complaint submitted by the customer about a delivered or failed order. */
    public static Complaint customer(Order o, ComplaintType t, String description, LocalDateTime now) {
        if (description == null || description.isBlank()) {
            throw new BusinessRuleException("Please describe the issue with your order.");
        }
        Complaint c = new Complaint();
        c.order = o;
        c.complaintType = t;
        c.raisedBy = RaisedBy.Customer;
        c.description = description.trim();
        c.status = ComplaintStatus.Open;
        c.createdAt = now;
        return c;
    }

    /** S3 (US-08): office staff approve the complaint (typically triggering a refund or discrepancy settlement). */
    public void approve(Long staffId, String reason, LocalDateTime now) {
        if (status != ComplaintStatus.Open) throw new BusinessRuleException("Complaint #" + complaintId + " is already decided.");
        if (reason == null || reason.isBlank()) throw new BusinessRuleException("A recorded decision reason is required.");
        this.status = ComplaintStatus.Approved;
        this.decidedBy = staffId;
        this.decisionReason = reason.trim();
        this.decidedAt = now;
    }

    /** S3 (US-08): office staff decline the complaint with a recorded reason. */
    public void decline(Long staffId, String reason, LocalDateTime now) {
        if (status != ComplaintStatus.Open) throw new BusinessRuleException("Complaint #" + complaintId + " is already decided.");
        if (reason == null || reason.isBlank()) throw new BusinessRuleException("A recorded reason is required to decline.");
        this.status = ComplaintStatus.Declined;
        this.decidedBy = staffId;
        this.decisionReason = reason.trim();
        this.decidedAt = now;
    }

    public Long getComplaintId() { return complaintId; }
    public Order getOrder() { return order; }
    public ComplaintType getComplaintType() { return complaintType; }
    public RaisedBy getRaisedBy() { return raisedBy; }
    public String getDescription() { return description; }
    public ComplaintStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public String getDecisionReason() { return decisionReason; }
    public Long getDecidedBy() { return decidedBy; }
}
