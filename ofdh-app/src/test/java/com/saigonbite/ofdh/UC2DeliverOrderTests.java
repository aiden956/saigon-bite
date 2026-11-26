package com.saigonbite.ofdh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.saigonbite.ofdh.Fixtures.Scenario;
import com.saigonbite.ofdh.controller.DeliveryController;
import com.saigonbite.ofdh.controller.DeliveryDtos.DeliveryInfo;
import com.saigonbite.ofdh.controller.DeliveryDtos.DeliveryOutcome;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import com.saigonbite.ofdh.domain.DeliveryState;
import com.saigonbite.ofdh.domain.FailureReason;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** Test cases T-07 to T-10 and T-17, derived from the UC2 post-conditions (section 2.2.2). Author: 523H0009. */
@SpringBootTest
class UC2DeliverOrderTests {
    @Autowired Fixtures fx;
    @Autowired DeliveryController controller;
    @Autowired JdbcTemplate jdbc;

    /** A COD order of 135,000 (2 x Pho bo at 3.5 km from a Normal hub) that is Ready. */
    private long readyCodOrder() {
        Scenario s = fx.hub(10);
        long a = fx.address(Fixtures.LOCAL, s.hubId(), "3.5");
        fx.load(s.hubId(), a, 5);
        return fx.readyOrder(s, a, 135_000);
    }

    private long pickedUp(long orderId, long shipper) {
        DeliveryInfo d = controller.claimOrder(orderId, shipper);
        controller.confirmPickup(d.deliveryId(), shipper);
        return d.deliveryId();
    }

    private String str(String sql, Object... args) {
        return jdbc.queryForObject(sql, String.class, args);
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    @Test
    @DisplayName("T-07 PC1: two shippers claim the same Ready order at the same time; exactly one Delivery is created")
    void t07() throws Exception {
        long orderId = readyCodOrder();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> results = new ArrayList<>();
        for (long shipper : List.of(Fixtures.SHIPPER_A, Fixtures.SHIPPER_B)) {
            results.add(pool.submit(() -> {
                start.await();
                try {
                    return controller.claimOrder(orderId, shipper);
                } catch (BusinessRuleException e) {
                    return e;
                }
            }));
        }
        start.countDown();
        List<Object> outcomes = new ArrayList<>();
        for (Future<Object> f : results) outcomes.add(f.get(20, TimeUnit.SECONDS));
        pool.shutdown();
        assertThat(outcomes).filteredOn(o -> o instanceof DeliveryInfo).hasSize(1);
        assertThat(outcomes).filteredOn(o -> o instanceof BusinessRuleException).singleElement()
                .satisfies(e -> assertThat(((BusinessRuleException) e).getMessage()).contains("already claimed"));
        assertThat(count("SELECT COUNT(*) FROM delivery WHERE order_id = ?", orderId)).isEqualTo(1);
    }

    @Test
    @DisplayName("T-08 PC2, PC3, PC4: COD due 135,000 and 135,000 collected: Delivered, Collected, receipt issued")
    void t08() {
        long orderId = readyCodOrder();
        long deliveryId = pickedUp(orderId, Fixtures.SHIPPER_A);
        DeliveryOutcome o = controller.confirmDelivery(deliveryId, Fixtures.SHIPPER_A, 135_000L);
        assertThat(o.state()).isEqualTo(DeliveryState.Delivered);
        assertThat(o.receiptNo()).isEqualTo("R-" + orderId);
        assertThat(o.discrepancy()).isFalse();
        assertThat(str("SELECT state FROM orders WHERE order_id = ?", orderId)).isEqualTo("Delivered");
        assertThat(str("SELECT status || ':' || collected_amount FROM payment WHERE order_id = ?", orderId)).isEqualTo("Collected:135000");
        assertThat(jdbc.queryForObject("SELECT outcome_at IS NOT NULL AND picked_up_at IS NOT NULL FROM delivery WHERE delivery_id = ?",
                Boolean.class, deliveryId)).isTrue();
        assertThat(count("SELECT COUNT(*) FROM complaint WHERE order_id = ?", orderId)).isZero();
    }

    @Test
    @DisplayName("T-09 PC3: COD due 135,000 and 130,000 collected: Delivered, Discrepancy and one open CashDiscrepancy review")
    void t09() {
        long orderId = readyCodOrder();
        long deliveryId = pickedUp(orderId, Fixtures.SHIPPER_A);
        DeliveryOutcome o = controller.confirmDelivery(deliveryId, Fixtures.SHIPPER_A, 130_000L);
        assertThat(o.discrepancy()).isTrue();
        assertThat(str("SELECT state FROM orders WHERE order_id = ?", orderId)).isEqualTo("Delivered");
        assertThat(str("SELECT status FROM payment WHERE order_id = ?", orderId)).isEqualTo("Discrepancy");
        assertThat(str("SELECT complaint_type || ':' || raised_by || ':' || status FROM complaint WHERE order_id = ?", orderId))
                .isEqualTo("CashDiscrepancy:System:Open");
        // a repeated confirmation records nothing twice
        controller.confirmDelivery(deliveryId, Fixtures.SHIPPER_A, 130_000L);
        assertThat(count("SELECT COUNT(*) FROM complaint WHERE order_id = ?", orderId)).isEqualTo(1);
    }

    @Test
    @DisplayName("T-10 PC5: CustomerUnreachable: Delivery and Order Failed, one DeliveryFailure review, no refund")
    void t10() {
        long orderId = readyCodOrder();
        long deliveryId = pickedUp(orderId, Fixtures.SHIPPER_A);
        DeliveryOutcome o = controller.reportFailure(deliveryId, Fixtures.SHIPPER_A, FailureReason.CustomerUnreachable, null);
        assertThat(o.state()).isEqualTo(DeliveryState.Failed);
        assertThat(str("SELECT state || ':' || failure_reason FROM delivery WHERE delivery_id = ?", deliveryId))
                .isEqualTo("Failed:CustomerUnreachable");
        assertThat(str("SELECT state FROM orders WHERE order_id = ?", orderId)).isEqualTo("Failed");
        assertThat(str("SELECT complaint_type || ':' || status FROM complaint WHERE order_id = ?", orderId)).isEqualTo("DeliveryFailure:Open");
        assertThat(count("SELECT COUNT(*) FROM refund WHERE order_id = ?", orderId)).isZero();
        assertThat(str("SELECT status FROM payment WHERE order_id = ?", orderId)).isEqualTo("Void");
    }

    @Test
    @DisplayName("T-17 FR9: shipper B cannot confirm shipper A's delivery, before or after A has delivered it")
    void t17() {
        long orderId = readyCodOrder();
        long deliveryId = pickedUp(orderId, Fixtures.SHIPPER_A);
        assertThatThrownBy(() -> controller.confirmDelivery(deliveryId, Fixtures.SHIPPER_B, 135_000L))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("another shipper");
        assertThat(str("SELECT state FROM delivery WHERE delivery_id = ?", deliveryId)).isEqualTo("PickedUp");
        assertThat(str("SELECT status FROM payment WHERE order_id = ?", orderId)).isEqualTo("Due");

        controller.confirmDelivery(deliveryId, Fixtures.SHIPPER_A, 135_000L);
        assertThatThrownBy(() -> controller.confirmDelivery(deliveryId, Fixtures.SHIPPER_B, 135_000L))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("another shipper");
        assertThatThrownBy(() -> controller.reportFailure(deliveryId, Fixtures.SHIPPER_B, FailureReason.Other, "x"))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(str("SELECT status FROM payment WHERE order_id = ?", orderId)).isEqualTo("Collected");
        assertThat(count("SELECT COUNT(*) FROM complaint WHERE order_id = ?", orderId)).isZero();
    }
}
