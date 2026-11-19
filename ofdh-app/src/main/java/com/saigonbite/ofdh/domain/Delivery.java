package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** One delivery attempt of one order by one shipper (UC2 main object, Delivery state machine 2.2.2, A-11). Author: 523H0009. */
@Entity
public class Delivery {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long deliveryId;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipper_id")
    private Shipper shipper;
    @Enumerated(EnumType.STRING)
    private DeliveryState state;
    private LocalDateTime claimedAt;
    private LocalDateTime pickedUpAt;
    private LocalDateTime outcomeAt;
    @Enumerated(EnumType.STRING)
    private FailureReason failureReason;
    private String failureNote;

    protected Delivery() {
    }

    /** PC1: the caller holds the order row lock and has checked that no delivery exists yet. */
    public static Delivery claim(Order o, Shipper s, LocalDateTime now) {
        if (o.getState() != OrderState.Ready) {
            throw new BusinessRuleException("Order #" + o.getOrderId() + " is not ready for pickup (it is " + o.getState() + ").");
        }
        Delivery d = new Delivery();
        d.order = o;
        d.shipper = s;
        d.state = DeliveryState.Claimed;
        d.claimedAt = now;
        return d;
    }

    /** FR9: only the assigned shipper may act on the delivery. */
    public void assertAssignee(Long shipperId) {
        if (!shipper.getAccountId().equals(shipperId)) {
            throw new BusinessRuleException("This delivery is assigned to another shipper.");
        }
    }

    public void pickUp(Long shipperId, LocalDateTime now) {
        assertAssignee(shipperId);
        if (state != DeliveryState.Claimed) throw new BusinessRuleException("The order is already picked up.");
        state = DeliveryState.PickedUp;
        pickedUpAt = now;
        order.markPickedUp(now);
    }

    /** PC2. */
    public void deliver(Long shipperId, LocalDateTime at) {
        assertAssignee(shipperId);
        if (state != DeliveryState.PickedUp) throw new BusinessRuleException("Pick the order up before confirming delivery.");
        state = DeliveryState.Delivered;
        outcomeAt = at;
        order.markDelivered(at);
    }

    /** PC5. */
    public void fail(Long shipperId, FailureReason reason, String note, LocalDateTime at) {
        assertAssignee(shipperId);
        if (state != DeliveryState.PickedUp) throw new BusinessRuleException("Pick the order up before reporting a failure.");
        if (reason == null) throw new BusinessRuleException("Choose a failure reason.");
        if (reason == FailureReason.Other && (note == null || note.isBlank())) {
            throw new BusinessRuleException("Describe the reason when you choose Other.");
        }
        state = DeliveryState.Failed;
        failureReason = reason;
        failureNote = note;
        outcomeAt = at;
        order.markFailed(at);
    }

    public Long getDeliveryId() { return deliveryId; }
    public Order getOrder() { return order; }
    public Shipper getShipper() { return shipper; }
    public DeliveryState getState() { return state; }
    public LocalDateTime getClaimedAt() { return claimedAt; }
    public LocalDateTime getPickedUpAt() { return pickedUpAt; }
    public LocalDateTime getOutcomeAt() { return outcomeAt; }
    public FailureReason getFailureReason() { return failureReason; }
    public String getFailureNote() { return failureNote; }
}
