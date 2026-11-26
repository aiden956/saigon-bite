package com.saigonbite.ofdh;

import static org.assertj.core.api.Assertions.assertThat;

import com.saigonbite.ofdh.domain.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests of the domain rules behind the test cases (no Spring context). Author: 523H0009. */
class DomainUnitTests {
    final PricingPolicy pricing = new PricingPolicy(15000, new BigDecimal("2"), 5000, new BigDecimal("5"), new BigDecimal("0.05"), 20000);

    @Test
    @DisplayName("A-02: delivery fee 15,000 for the first 2 km plus 5,000 per started extra km")
    void deliveryFee() {
        assertThat(pricing.deliveryFee(new BigDecimal("1.2"))).isEqualTo(15000);
        assertThat(pricing.deliveryFee(new BigDecimal("2.0"))).isEqualTo(15000);
        assertThat(pricing.deliveryFee(new BigDecimal("2.01"))).isEqualTo(20000);
        assertThat(pricing.deliveryFee(new BigDecimal("3.5"))).isEqualTo(25000);
        assertThat(pricing.deliveryFee(new BigDecimal("5.0"))).isEqualTo(30000);
        assertThat(pricing.withinRange(new BigDecimal("5.0"))).isTrue();
        assertThat(pricing.withinRange(new BigDecimal("5.1"))).isFalse();
    }

    @Test
    @DisplayName("A-03, Hub state machine: Quiet below 30 %, Busy at capacity; a paused hub takes no order")
    void loadBands() {
        Brand b = new Brand("B", "c");
        Hub h = Hub.create(new HubForm("H", "D", "A", 10, LocalTime.of(9, 0), LocalTime.of(22, 0), List.of()), List.of(b), 1L,
                LocalDateTime.now());
        assertThat(h.loadBand(0)).isEqualTo(LoadBand.Quiet);
        assertThat(h.loadBand(2)).isEqualTo(LoadBand.Quiet);
        assertThat(h.loadBand(3)).isEqualTo(LoadBand.Normal);
        assertThat(h.loadBand(9)).isEqualTo(LoadBand.Normal);
        assertThat(h.loadBand(10)).isEqualTo(LoadBand.Busy);
        assertThat(h.acceptsNewOrder(9)).isTrue();
        assertThat(h.acceptsNewOrder(10)).isFalse();
        h.pause(1L, LocalDateTime.now());
        assertThat(h.acceptsNewOrder(0)).isFalse();
    }

    @Test
    @DisplayName("A-04: one discount only, the larger of the voucher and the quiet incentive (5 %, max 20,000)")
    void discounts() {
        Voucher v = new Voucher("V", DiscountType.Fixed, 3000, 3000, 0, java.time.LocalDate.MIN, java.time.LocalDate.MAX, 10);
        assertThat(v.discountFor(110000)).isEqualTo(3000);
        Voucher pct = new Voucher("P", DiscountType.Percent, 10, 20000, 0, java.time.LocalDate.MIN, java.time.LocalDate.MAX, 10);
        assertThat(pct.discountFor(500000)).isEqualTo(20000); // capped
        assertThat(pct.discountFor(110000)).isEqualTo(11000);
    }

    @Test
    @DisplayName("Payment state machine: cash equal to the amount due is Collected, otherwise Discrepancy")
    void cash() {
        CashPayment ok = CashPayment.due(135000);
        assertThat(ok.recordCollection(135000, LocalDateTime.now())).isTrue();
        assertThat(ok.getStatus()).isEqualTo(PaymentStatus.Collected);
        CashPayment short_ = CashPayment.due(135000);
        assertThat(short_.recordCollection(130000, LocalDateTime.now())).isFalse();
        assertThat(short_.getStatus()).isEqualTo(PaymentStatus.Discrepancy);
    }
}
