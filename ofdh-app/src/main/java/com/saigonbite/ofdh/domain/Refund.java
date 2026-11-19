package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** A refund of an online payment (created by S3; read by UC4 for net sales). Author: 523H0009. */
@Entity
public class Refund {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long refundId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "complaint_id")
    private Complaint complaint;
    private long amount;
    @Enumerated(EnumType.STRING)
    private RefundStatus status;
    private LocalDateTime requestedAt;
    private LocalDateTime completedAt;

    protected Refund() {
    }

    public static Refund completed(Order o, long amount, LocalDateTime requestedAt, LocalDateTime completedAt) {
        Refund r = new Refund();
        r.order = o;
        r.amount = amount;
        r.status = RefundStatus.Completed;
        r.requestedAt = requestedAt;
        r.completedAt = completedAt;
        return r;
    }

    public Long getRefundId() { return refundId; }
    public long getAmount() { return amount; }
    public RefundStatus getStatus() { return status; }
    public LocalDateTime getCompletedAt() { return completedAt; }
}
