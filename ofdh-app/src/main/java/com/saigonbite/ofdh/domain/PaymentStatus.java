package com.saigonbite.ofdh.domain;

/** States of the Payment state machine (2.2.4). Author: 523H0009. */
public enum PaymentStatus {
    Due, Collected, Discrepancy, Void, Paid, RefundPending, Refunded
}
