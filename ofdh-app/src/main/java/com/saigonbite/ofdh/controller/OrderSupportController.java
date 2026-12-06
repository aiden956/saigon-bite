package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.dataaccess.ComplaintRepository;
import com.saigonbite.ofdh.dataaccess.OrderRepository;
import com.saigonbite.ofdh.dataaccess.PaymentGateway;
import com.saigonbite.ofdh.dataaccess.RefundRepository;
import com.saigonbite.ofdh.domain.*;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Support flow S3: customer cancellation before kitchen acceptance (FR21, A-05), customer complaints after delivery or
 * failure (FR22), and Office Staff review, refund issuance, and COD discrepancy settlement (US-08). Author: 523H0009.
 */
@Service
public class OrderSupportController {
    private final OrderRepository orders;
    private final ComplaintRepository complaints;
    private final RefundRepository refunds;
    private final PaymentGateway gateway;
    private final Clock clock;

    public OrderSupportController(OrderRepository orders, ComplaintRepository complaints, RefundRepository refunds,
                                  PaymentGateway gateway, Clock clock) {
        this.orders = orders;
        this.complaints = complaints;
        this.refunds = refunds;
        this.gateway = gateway;
        this.clock = clock;
    }

    public record ComplaintRow(Long complaintId, Long orderId, String hubName, String customerName, OrderState orderState,
                               long orderTotal, PaymentMethod paymentMethod, PaymentStatus paymentStatus,
                               Long collectedAmount, String discrepancyNote, ComplaintType type, RaisedBy raisedBy,
                               String description, ComplaintStatus status, LocalDateTime createdAt,
                               LocalDateTime decidedAt, String decisionReason) {
        public boolean canRefundOnline() {
            return paymentMethod != PaymentMethod.Cash
                    && (paymentStatus == PaymentStatus.Paid || paymentStatus == PaymentStatus.RefundPending);
        }

        public boolean isCodDiscrepancy() {
            return paymentMethod == PaymentMethod.Cash && paymentStatus == PaymentStatus.Discrepancy;
        }
    }

    public record PendingRefundRow(Long orderId, String hubName, String customerName, OrderState orderState,
                                   long orderTotal, PaymentMethod paymentMethod, LocalDateTime closedAt,
                                   String reason) {}

    /** FR21 / A-05: customer cancels an order while it is still PendingKitchen. */
    @Transactional
    public Order cancelOrder(Long orderId, Long customerId) {
        Order o = orders.findByIdForUpdate(orderId)
                .filter(x -> x.getCustomer().getAccountId().equals(customerId))
                .orElseThrow(() -> new BusinessRuleException("Order not found."));
        o.markCancelled(LocalDateTime.now(clock));
        return orders.save(o);
    }

    /** FR22: customer submits a complaint on a Delivered or Failed order. */
    @Transactional
    public Complaint submitComplaint(Long orderId, Long customerId, ComplaintType type, String description) {
        Order o = orders.findById(orderId)
                .filter(x -> x.getCustomer().getAccountId().equals(customerId))
                .orElseThrow(() -> new BusinessRuleException("Order not found."));
        if (o.getState() != OrderState.Delivered && o.getState() != OrderState.Failed) {
            throw new BusinessRuleException("You can submit a complaint once an order has been delivered or marked failed.");
        }
        if (type == null) {
            throw new BusinessRuleException("Choose the issue category.");
        }
        return complaints.save(Complaint.customer(o, type, description, LocalDateTime.now(clock)));
    }

    @Transactional(readOnly = true)
    public List<Complaint> complaintsForOrder(Long orderId) {
        return complaints.findByOrderOrderId(orderId);
    }

    @Transactional(readOnly = true)
    public List<Refund> refundsForOrder(Long orderId) {
        return refunds.findByOrderOrderId(orderId);
    }

    @Transactional(readOnly = true)
    public List<ComplaintRow> listComplaints(ComplaintStatus status) {
        List<Complaint> rows = status == null ? complaints.findAllWithDetails() : complaints.findByStatusWithDetails(status);
        return rows.stream().map(c -> {
            Order o = c.getOrder();
            Payment p = o.getPayment();
            Long collected = p instanceof CashPayment cp ? cp.getCollectedAmount() : null;
            String discNote = p instanceof CashPayment cp ? cp.getDiscrepancyNote() : null;
            return new ComplaintRow(c.getComplaintId(), o.getOrderId(), o.getHub().getName(), o.getCustomer().getFullName(),
                    o.getState(), o.getTotalDue(), p.getMethod(), p.getStatus(), collected, discNote,
                    c.getComplaintType(), c.getRaisedBy(), c.getDescription(), c.getStatus(),
                    c.getCreatedAt(), c.getDecidedAt(), c.getDecisionReason());
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<PendingRefundRow> listPendingRefundOrders() {
        return orders.findRefundPendingOrders().stream().map(o -> new PendingRefundRow(
                o.getOrderId(), o.getHub().getName(), o.getCustomer().getFullName(), o.getState(),
                o.getTotalDue(), o.getPayment().getMethod(), o.getClosedAt(),
                o.getRejectReason() != null ? o.getRejectReason() : "Customer cancelled before kitchen accepted"
        )).toList();
    }

    /** US-08: Office Staff approve a complaint, issuing an online refund or settling a COD discrepancy. */
    @Transactional
    public void approveComplaint(Long complaintId, Long officeStaffId, Long refundAmount, String reason) {
        Complaint c = complaints.findById(complaintId)
                .orElseThrow(() -> new BusinessRuleException("Complaint not found."));
        LocalDateTime now = LocalDateTime.now(clock);
        Order o = orders.findByIdForUpdate(c.getOrder().getOrderId())
                .orElseThrow(() -> new BusinessRuleException("Order not found."));
        Payment p = o.getPayment();

        if (c.getComplaintType() == ComplaintType.CashDiscrepancy && p instanceof CashPayment cp
                && cp.getStatus() == PaymentStatus.Discrepancy) {
            c.approve(officeStaffId, reason, now);
            cp.settleDiscrepancy(reason);
            complaints.save(c);
            orders.save(o);
            return;
        }

        c.approve(officeStaffId, reason, now);
        if (refundAmount != null && refundAmount > 0) {
            if (!(p instanceof OnlinePayment op)) {
                throw new BusinessRuleException("Online refund only applies to wallet or card payments.");
            }
            if (refundAmount > o.getTotalDue()) {
                throw new BusinessRuleException("Refund amount cannot exceed the order total (" + o.getTotalDue() + " VND).");
            }
            PaymentGateway.RefundResult r = gateway.refund(op.getProviderReference(), refundAmount);
            if (!r.success()) {
                throw new BusinessRuleException("Payment gateway refused the refund: " + r.message());
            }
            op.markRefunded();
            refunds.save(Refund.completed(o, c, refundAmount, c.getCreatedAt(), now));
        }
        complaints.save(c);
        orders.save(o);
    }

    /** US-08: Office Staff decline a complaint with a mandatory recorded reason. */
    @Transactional
    public void declineComplaint(Long complaintId, Long officeStaffId, String reason) {
        Complaint c = complaints.findById(complaintId)
                .orElseThrow(() -> new BusinessRuleException("Complaint not found."));
        c.decline(officeStaffId, reason, LocalDateTime.now(clock));
        complaints.save(c);
    }

    /** US-08: Office Staff process a pending online refund on a cancelled or kitchen-rejected order. */
    @Transactional
    public Refund processPendingRefund(Long orderId, Long officeStaffId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Record a short reason when issuing the refund.");
        }
        Order o = orders.findByIdForUpdate(orderId)
                .orElseThrow(() -> new BusinessRuleException("Order not found."));
        if (!(o.getPayment() instanceof OnlinePayment op) || op.getStatus() != PaymentStatus.RefundPending) {
            throw new BusinessRuleException("This order does not have a pending online refund.");
        }
        PaymentGateway.RefundResult r = gateway.refund(op.getProviderReference(), o.getTotalDue());
        if (!r.success()) {
            throw new BusinessRuleException("Payment gateway refused the refund: " + r.message());
        }
        LocalDateTime now = LocalDateTime.now(clock);
        op.markRefunded();
        orders.save(o);
        LocalDateTime reqAt = o.getClosedAt() != null ? o.getClosedAt() : now;
        return refunds.save(Refund.completed(o, o.getTotalDue(), reqAt, now));
    }
}
