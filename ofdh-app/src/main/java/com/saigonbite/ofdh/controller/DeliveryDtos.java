package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.domain.DeliveryState;
import com.saigonbite.ofdh.domain.FailureReason;
import com.saigonbite.ofdh.domain.PaymentMethod;
import com.saigonbite.ofdh.domain.PaymentStatus;
import java.time.LocalDateTime;

/** Data passed between ShipperDeliveryView and DeliveryController (UC2 SSD messages). Author: 523H0009. */
public final class DeliveryDtos {
    private DeliveryDtos() {
    }

    public record ReadyOrderRow(Long orderId, String hubName, String hubAddress, String deliverTo, long totalDue,
                                PaymentMethod paymentMethod, LocalDateTime readyAt) {}

    public record DeliveryInfo(Long deliveryId, Long orderId, DeliveryState state, String hubName, String deliverTo,
                               long amountDue, PaymentMethod paymentMethod, PaymentStatus paymentStatus,
                               LocalDateTime claimedAt, LocalDateTime pickedUpAt, LocalDateTime outcomeAt,
                               FailureReason failureReason) {}

    /** confirmDelivery and reportFailure result: the receipt number, or the office review that was opened. */
    public record DeliveryOutcome(Long deliveryId, Long orderId, DeliveryState state, String receiptNo, boolean discrepancy,
                                  Long reviewId, String message) {}
}
