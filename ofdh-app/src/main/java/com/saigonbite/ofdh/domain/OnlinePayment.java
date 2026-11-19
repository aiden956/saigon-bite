package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Online payment captured by the (mock) gateway before the order is stored (A-12). No card number is stored (NFR4). Author: 523H0009. */
@Entity
@DiscriminatorValue("ONLINE")
public class OnlinePayment extends Payment {
    @Enumerated(EnumType.STRING)
    private PaymentMethod method;
    private String providerReference;
    private LocalDateTime capturedAt;

    protected OnlinePayment() {
    }

    private OnlinePayment(long amount, PaymentMethod method, String ref, LocalDateTime capturedAt) {
        super(amount, PaymentStatus.Paid);
        this.method = method;
        this.providerReference = ref;
        this.capturedAt = capturedAt;
    }

    public static OnlinePayment paid(long amount, PaymentMethod method, String ref, LocalDateTime capturedAt) {
        return new OnlinePayment(amount, method, ref, capturedAt);
    }

    @Override
    public PaymentMethod getMethod() { return method; }
    public String getProviderReference() { return providerReference; }
    public LocalDateTime getCapturedAt() { return capturedAt; }
}
