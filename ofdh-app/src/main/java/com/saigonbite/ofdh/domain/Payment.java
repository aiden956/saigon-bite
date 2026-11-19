package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Abstract payment of one order (UC1 PC4). Single table payment with discriminator payment_type. Author: 523H0009. */
@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "payment_type", length = 6)
public abstract class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long paymentId;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;
    private long amount;
    @Enumerated(EnumType.STRING)
    protected PaymentStatus status;
    private LocalDateTime createdAt;

    protected Payment() {
    }

    protected Payment(long amount, PaymentStatus status) {
        this.amount = amount;
        this.status = status;
    }

    void attachTo(Order order, LocalDateTime now) {
        this.order = order;
        this.createdAt = now;
    }

    /**
     * Payment state machine (2.2.4): when the order closes without delivery, cash that was never collected becomes Void;
     * a captured online payment becomes RefundPending if the kitchen rejected the order (event 27). After a failed
     * delivery an online payment stays Paid until the office decides (A-07).
     */
    public void orderClosedWithoutDelivery(boolean rejectedByKitchen) {
        if (status == PaymentStatus.Due) status = PaymentStatus.Void;
        else if (status == PaymentStatus.Paid && rejectedByKitchen) status = PaymentStatus.RefundPending;
    }

    /** S3: the provider confirmed the refund. */
    public void markRefunded() {
        if (status != PaymentStatus.Paid && status != PaymentStatus.RefundPending) {
            throw new BusinessRuleException("Only a captured payment can be refunded.");
        }
        status = PaymentStatus.Refunded;
    }

    public abstract PaymentMethod getMethod();

    public Long getPaymentId() { return paymentId; }
    public long getAmount() { return amount; }
    public PaymentStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
