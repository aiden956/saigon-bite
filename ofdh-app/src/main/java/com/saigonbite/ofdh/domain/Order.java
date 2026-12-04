package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * The order (UC1 main object). UC1 creates it in PendingKitchen; S1 and UC2 move it through the Order state machine
 * (2.2.1). Every transition checks the current state, so an action out of order is refused. Author: 523H0009.
 */
@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orderId;
    private String idempotencyKey;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hub_id")
    private Hub hub;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "address_id")
    private DeliveryAddress address;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voucher_id")
    private Voucher voucher;
    @Enumerated(EnumType.STRING)
    private OrderState state;
    private LocalDateTime placedAt;
    private LocalDateTime acceptedAt;
    private LocalDateTime preparingAt;
    private LocalDateTime readyAt;
    private LocalDateTime closedAt;
    private String rejectReason;
    private BigDecimal distanceKm;
    private String deliveryAddressSnapshot;
    private long foodSubtotal;
    private long deliveryFee;
    private long discountAmount;
    @Enumerated(EnumType.STRING)
    private DiscountSource discountSource;
    private long totalDue;
    private LocalDateTime archivedAt;
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderLineId")
    private List<OrderLine> lines = new ArrayList<>();
    @OneToOne(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Payment payment;

    protected Order() {
    }

    /** UC1 PC1, PC3: one order in PendingKitchen whose amounts are fixed from the quote. */
    public static Order place(Customer c, Hub h, DeliveryAddress a, PriceQuote q, String key, Voucher appliedVoucher,
                              LocalDateTime now) {
        Order o = new Order();
        o.customer = c;
        o.hub = h;
        o.address = a;
        o.idempotencyKey = key;
        o.state = OrderState.PendingKitchen;
        o.placedAt = now;
        o.distanceKm = q.distanceKm();
        o.deliveryAddressSnapshot = a.snapshot();
        o.foodSubtotal = q.foodSubtotal();
        o.deliveryFee = q.deliveryFee();
        o.discountAmount = q.discount();
        o.discountSource = q.discountSource();
        o.totalDue = q.total();
        o.voucher = q.discountSource() == DiscountSource.Voucher ? appliedVoucher : null;
        return o;
    }

    /** UC1 PC2: the line keeps the item name and unit price of this moment. */
    public void addLine(MenuItem item, int qty) {
        lines.add(new OrderLine(this, item, qty));
    }

    /** UC1 PC4: exactly one payment, for the total due. */
    public void attachPayment(Payment p, LocalDateTime now) {
        if (payment != null) throw new BusinessRuleException("The order already has a payment.");
        if (p.getAmount() != totalDue) throw new BusinessRuleException("The payment amount differs from the total due.");
        p.attachTo(this, now);
        payment = p;
    }

    // ---- S1 kitchen transitions (support flow, needed so UC1 and UC2 meet in one system)

    public void markAccepted(LocalDateTime at) {
        require(OrderState.PendingKitchen, "accept");
        state = OrderState.Accepted;
        acceptedAt = at;
    }

    public void markRejected(String reason, LocalDateTime at) {
        require(OrderState.PendingKitchen, "reject");
        if (reason == null || reason.isBlank()) throw new BusinessRuleException("A reason is required to reject an order.");
        state = OrderState.Rejected;
        rejectReason = reason.trim();
        closedAt = at;
        payment.orderClosedWithoutDelivery(true);
    }

    /** S3 (FR21, A-05): customer cancels before the kitchen accepts the order. */
    public void markCancelled(LocalDateTime at) {
        require(OrderState.PendingKitchen, "cancel");
        state = OrderState.Cancelled;
        closedAt = at;
        payment.orderClosedWithoutDelivery(true);
    }

    /** S4 (FR24, A-10): archive a closed order older than the retention period. */
    public void archive(LocalDateTime at) {
        if (isOpen()) throw new BusinessRuleException("Cannot archive open order #" + orderId + ".");
        if (archivedAt == null) archivedAt = at;
    }

    public void markPreparing(LocalDateTime at) {
        require(OrderState.Accepted, "start preparing");
        state = OrderState.Preparing;
        preparingAt = at;
    }

    public void markReady(LocalDateTime at) {
        require(OrderState.Preparing, "mark ready");
        state = OrderState.Ready;
        readyAt = at;
    }

    // ---- UC2 delivery transitions

    public void markPickedUp(LocalDateTime at) {
        require(OrderState.Ready, "pick up");
        state = OrderState.PickedUp;
    }

    public void markDelivered(LocalDateTime at) {
        require(OrderState.PickedUp, "deliver");
        state = OrderState.Delivered;
        closedAt = at;
    }

    public void markFailed(LocalDateTime at) {
        require(OrderState.PickedUp, "report a failure for");
        state = OrderState.Failed;
        closedAt = at;
        payment.orderClosedWithoutDelivery(false);
    }

    private void require(OrderState expected, String action) {
        if (state != expected) {
            throw new BusinessRuleException("Cannot " + action + " order #" + orderId + ": it is " + state + ".");
        }
    }

    public boolean isOpen() {
        return switch (state) {
            case PendingKitchen, Accepted, Preparing, Ready, PickedUp -> true;
            default -> false;
        };
    }

    public Long getOrderId() { return orderId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Customer getCustomer() { return customer; }
    public Hub getHub() { return hub; }
    public DeliveryAddress getAddress() { return address; }
    public Voucher getVoucher() { return voucher; }
    public OrderState getState() { return state; }
    public LocalDateTime getPlacedAt() { return placedAt; }
    public LocalDateTime getAcceptedAt() { return acceptedAt; }
    public LocalDateTime getPreparingAt() { return preparingAt; }
    public LocalDateTime getReadyAt() { return readyAt; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public LocalDateTime getArchivedAt() { return archivedAt; }
    public String getRejectReason() { return rejectReason; }
    public BigDecimal getDistanceKm() { return distanceKm; }
    public String getDeliveryAddressSnapshot() { return deliveryAddressSnapshot; }
    public long getFoodSubtotal() { return foodSubtotal; }
    public long getDeliveryFee() { return deliveryFee; }
    public long getDiscountAmount() { return discountAmount; }
    public DiscountSource getDiscountSource() { return discountSource; }
    public long getTotalDue() { return totalDue; }
    public List<OrderLine> getLines() { return lines; }
    public Payment getPayment() { return payment; }
}
