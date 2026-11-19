package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.PaymentMethod;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * Mock provider for the demo (A-06). A token ending in 0002 is declined, every other token is approved. Results are
 * remembered per idempotency key. Author: 523H0009.
 */
@Component
public class MockPaymentGateway implements PaymentGateway {
    private record Entry(long amount, CaptureResult result) {}

    private final Map<String, Entry> byKey = new ConcurrentHashMap<>();
    private final AtomicInteger successfulCharges = new AtomicInteger();

    @Override
    public synchronized CaptureResult capture(String key, long amount, PaymentMethod method, String token) {
        Entry first = byKey.get(key);
        if (first != null) {
            if (first.amount() != amount) {
                return new CaptureResult(false, null, "Rejected: this payment key was already used for another amount.");
            }
            return first.result();
        }
        CaptureResult r;
        if (token != null && token.replaceAll("\\s", "").endsWith("0002")) {
            r = new CaptureResult(false, null, "The payment was declined by the provider (mock). No order was placed.");
        } else {
            r = new CaptureResult(true, "MOCK-" + Integer.toHexString(key.hashCode()).toUpperCase(), "Approved");
            successfulCharges.incrementAndGet();
        }
        byKey.put(key, new Entry(amount, r));
        return r;
    }

    /** For tests: how many distinct charges succeeded. */
    public int successfulCharges() {
        return successfulCharges.get();
    }
}
