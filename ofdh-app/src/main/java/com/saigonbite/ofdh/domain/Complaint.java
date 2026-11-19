package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** A complaint or office review about an order. UC2 opens system reviews; S3 decides them. Author: 523H0009. */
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

    public Long getComplaintId() { return complaintId; }
    public Order getOrder() { return order; }
    public ComplaintType getComplaintType() { return complaintType; }
    public RaisedBy getRaisedBy() { return raisedBy; }
    public String getDescription() { return description; }
    public ComplaintStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
