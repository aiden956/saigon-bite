package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.controller.DeliveryDtos.*;
import com.saigonbite.ofdh.dataaccess.*;
import com.saigonbite.ofdh.domain.*;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Use case controller for UC2 Deliver an order. Each system operation runs in one transaction with the row locked FOR
 * UPDATE (NFR5). shipperId always comes from the signed-in session, never from the request body.
 * Author: 523H0009 (Le Duy Hai Dang).
 */
@Service
public class DeliveryController {
    private final DeliveryRepository deliveries;
    private final OrderRepository orders;
    private final ShipperRepository shippers;
    private final ComplaintRepository complaints;
    private final Clock clock;
    private final TransactionTemplate tx;

    public DeliveryController(DeliveryRepository deliveries, OrderRepository orders, ShipperRepository shippers,
                              ComplaintRepository complaints, Clock clock, PlatformTransactionManager txm) {
        this.deliveries = deliveries;
        this.orders = orders;
        this.shippers = shippers;
        this.complaints = complaints;
        this.clock = clock;
        this.tx = new TransactionTemplate(txm);
    }

    /** SSD 1: every ready order that nobody has claimed (A-18). */
    public List<ReadyOrderRow> listReadyOrders(Long shipperId) {
        return tx.execute(s -> orders.findReadyUnclaimed().stream()
                .map(o -> new ReadyOrderRow(o.getOrderId(), o.getHub().getName(), o.getHub().getAddressText(),
                        o.getDeliveryAddressSnapshot(), o.getTotalDue(), o.getPayment().getMethod(), o.getReadyAt()))
                .toList());
    }

    /** The shipper's open deliveries first, then the 10 most recent finished ones. */
    public List<DeliveryInfo> myDeliveries(Long shipperId) {
        return tx.execute(s -> {
            List<Delivery> all = deliveries.findByShipper(shipperId);
            java.util.stream.Stream<Delivery> open = all.stream()
                    .filter(d -> d.getState() == DeliveryState.Claimed || d.getState() == DeliveryState.PickedUp);
            java.util.stream.Stream<Delivery> done = all.stream()
                    .filter(d -> d.getState() == DeliveryState.Delivered || d.getState() == DeliveryState.Failed).limit(10);
            return java.util.stream.Stream.concat(open, done).map(this::info).toList();
        });
    }

    /** SSD 2 claimOrder (PC1): the order row lock lets only one of two simultaneous claims through (T-07). */
    public DeliveryInfo claimOrder(Long orderId, Long shipperId) {
        try {
            return tx.execute(s -> {
                Order order = orders.findByIdForUpdate(orderId).orElseThrow(() -> new BusinessRuleException("Unknown order."));
                if (order.getState() != OrderState.Ready || deliveries.existsActiveForOrder(orderId)) {
                    throw new BusinessRuleException("Order #" + orderId + " was already claimed by another shipper.");
                }
                Shipper shipper = shippers.findById(shipperId).orElseThrow(() -> new BusinessRuleException("Unknown shipper."));
                Delivery d = deliveries.save(Delivery.claim(order, shipper, now()));
                return info(d);
            });
        } catch (DataIntegrityViolationException e) { // UNIQUE (order_id) on delivery is the backstop
            throw new BusinessRuleException("Order #" + orderId + " was already claimed by another shipper.");
        }
    }

    /** SSD 3 confirmPickup: only the assigned shipper (FR9). */
    public DeliveryInfo confirmPickup(Long deliveryId, Long shipperId) {
        return tx.execute(s -> {
            Delivery d = lock(deliveryId);
            d.pickUp(shipperId, now());
            return info(d);
        });
    }

    /** SSD 4a confirmDelivery (PC2, PC3, PC4). A repeated confirmation returns the stored outcome. */
    public DeliveryOutcome confirmDelivery(Long deliveryId, Long shipperId, Long cash) {
        return tx.execute(s -> {
            Delivery d = lock(deliveryId);
            d.assertAssignee(shipperId);
            Order order = d.getOrder();
            if (d.getState() == DeliveryState.Delivered) {
                return delivered(d, order.getPayment().getStatus() == PaymentStatus.Discrepancy, null, "Already confirmed.");
            }
            LocalDateTime now = now();
            d.deliver(shipperId, now);
            boolean discrepancy = false;
            Long reviewId = null;
            if (order.getPayment() instanceof CashPayment cp) {
                if (cash == null) throw new BusinessRuleException("Enter the cash collected.");
                if (!cp.recordCollection(cash, now)) {
                    discrepancy = true;
                    reviewId = complaints.save(Complaint.system(order, ComplaintType.CashDiscrepancy,
                            cp.getDiscrepancyNote(), now)).getComplaintId();
                }
            }
            return delivered(d, discrepancy, reviewId, discrepancy ? "Delivered. The cash differs from the amount due; "
                    + "an office review was opened." : "Delivered. Receipt issued.");
        });
    }

    /** SSD 4b reportFailure (PC5): a DeliveryFailure review is opened and no refund is created (A-07). */
    public DeliveryOutcome reportFailure(Long deliveryId, Long shipperId, FailureReason reason, String note) {
        return tx.execute(s -> {
            Delivery d = lock(deliveryId);
            d.assertAssignee(shipperId);
            if (d.getState() == DeliveryState.Failed) {
                return new DeliveryOutcome(d.getDeliveryId(), d.getOrder().getOrderId(), d.getState(), null, false, null,
                        "Already reported.");
            }
            LocalDateTime now = now();
            d.fail(shipperId, reason, note, now);
            Complaint review = complaints.save(Complaint.system(d.getOrder(), ComplaintType.DeliveryFailure,
                    reason + (note == null || note.isBlank() ? "" : ": " + note), now));
            return new DeliveryOutcome(d.getDeliveryId(), d.getOrder().getOrderId(), d.getState(), null, false,
                    review.getComplaintId(), "Failure recorded. Office review #" + review.getComplaintId() + " was opened.");
        });
    }

    private Delivery lock(Long deliveryId) {
        return deliveries.findByIdForUpdate(deliveryId).orElseThrow(() -> new BusinessRuleException("Unknown delivery."));
    }

    private DeliveryOutcome delivered(Delivery d, boolean discrepancy, Long reviewId, String message) {
        return new DeliveryOutcome(d.getDeliveryId(), d.getOrder().getOrderId(), d.getState(),
                "R-" + d.getOrder().getOrderId(), discrepancy, reviewId, message);
    }

    private DeliveryInfo info(Delivery d) {
        Order o = d.getOrder();
        return new DeliveryInfo(d.getDeliveryId(), o.getOrderId(), d.getState(), o.getHub().getName(),
                o.getDeliveryAddressSnapshot(), o.getTotalDue(), o.getPayment().getMethod(), o.getPayment().getStatus(),
                d.getClaimedAt(), d.getPickedUpAt(), d.getOutcomeAt(), d.getFailureReason());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
