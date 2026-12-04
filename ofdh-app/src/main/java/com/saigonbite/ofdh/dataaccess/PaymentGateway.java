package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.PaymentMethod;

/**
 * Adapter to the online payment provider. Contract: idempotent per key. The same key and amount return the first result
 * (no second charge); the same key with another amount is rejected. Author: 523H0009.
 */
public interface PaymentGateway {
    record CaptureResult(boolean success, String providerReference, String message) {}
    record RefundResult(boolean success, String refundReference, String message) {}

    /** The card or wallet token is passed through and never stored (NFR4). */
    CaptureResult capture(String key, long amount, PaymentMethod method, String cardOrWalletToken);

    /** S3: refund a captured online payment via the provider. */
    RefundResult refund(String providerReference, long amount);
}
