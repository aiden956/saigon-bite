package com.saigonbite.ofdh;

import static org.assertj.core.api.Assertions.assertThat;

import com.saigonbite.ofdh.Fixtures.Scenario;
import com.saigonbite.ofdh.controller.PlaceOrderController;
import com.saigonbite.ofdh.controller.PlaceOrderDtos.*;
import com.saigonbite.ofdh.dataaccess.MockPaymentGateway;
import com.saigonbite.ofdh.dataaccess.PaymentGateway;
import com.saigonbite.ofdh.domain.*;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** Test cases T-01 to T-06, derived from the UC1 post-conditions (section 2.2.1). Author: 523H0009. */
@SpringBootTest
class UC1PlaceOrderTests {
    @Autowired Fixtures fx;
    @Autowired PlaceOrderController controller;
    @Autowired MockPaymentGateway gateway;
    @Autowired JdbcTemplate jdbc;

    /** Hub at load 5/10 (Normal, so no quiet incentive) and an address 3.5 km away. */
    private record Setup(Scenario s, long address) {}

    private Setup normalHub(long customer) {
        Scenario s = fx.hub(10);
        long a = fx.address(customer, s.hubId(), "3.5");
        fx.load(s.hubId(), a, 5);
        return new Setup(s, a);
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    @Test
    @DisplayName("T-01 PC1, PC3, PC4: valid COD order is stored once in PendingKitchen with total 135,000")
    void t01() {
        Setup x = normalHub(Fixtures.LOCAL);
        QuoteResult q = controller.priceOrder(new OrderDraft(Fixtures.LOCAL, x.address(), x.s().hubId(),
                List.of(new LineRequest(x.s().pho(), 2)), null));
        assertThat(q.ok()).isTrue();
        assertThat(q.quote().foodSubtotal()).isEqualTo(110_000);
        assertThat(q.quote().deliveryFee()).isEqualTo(25_000);
        assertThat(q.quote().total()).isEqualTo(135_000);

        String key = Fixtures.key();
        OrderConfirmation c = controller.confirmOrder(fx.cod(key, Fixtures.LOCAL, x.address(), x.s(), 2, 135_000));
        assertThat(c.outcome()).isEqualTo(Outcome.Placed);
        assertThat(count("SELECT COUNT(*) FROM orders WHERE idempotency_key = ?", key)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT state FROM orders WHERE order_id = ?", String.class, c.orderId())).isEqualTo("PendingKitchen");
        assertThat(jdbc.queryForObject("SELECT total_due FROM orders WHERE order_id = ?", Long.class, c.orderId())).isEqualTo(135_000L);
        assertThat(jdbc.queryForObject("SELECT payment_type || ':' || status || ':' || amount FROM payment WHERE order_id = ?",
                String.class, c.orderId())).isEqualTo("CASH:Due:135000");
    }

    @Test
    @DisplayName("T-02a PC1: the same COD submission twice, in sequence and concurrently, stores one order; capture is never called")
    void t02a() throws Exception {
        Setup x = normalHub(Fixtures.LOCAL);
        int chargesBefore = gateway.successfulCharges();
        String key = Fixtures.key();
        OrderConfirmation first = controller.confirmOrder(fx.cod(key, Fixtures.LOCAL, x.address(), x.s(), 2, 135_000));
        OrderConfirmation second = controller.confirmOrder(fx.cod(key, Fixtures.LOCAL, x.address(), x.s(), 2, 135_000));
        assertThat(second.outcome()).isEqualTo(Outcome.AlreadyPlaced);
        assertThat(second.orderId()).isEqualTo(first.orderId());

        String key2 = Fixtures.key();
        List<OrderConfirmation> both = concurrently(() -> controller.confirmOrder(fx.cod(key2, Fixtures.LOCAL, x.address(), x.s(), 2, 135_000)));
        assertThat(both.get(0).orderId()).isEqualTo(both.get(1).orderId());
        assertThat(count("SELECT COUNT(*) FROM orders WHERE idempotency_key = ?", key2)).isEqualTo(1);
        assertThat(gateway.successfulCharges()).isEqualTo(chargesBefore);
    }

    @Test
    @DisplayName("T-02b PC1, PC4: a tourist card submission sent twice at the same moment gives one order and exactly one charge")
    void t02b() throws Exception {
        Setup x = normalHub(Fixtures.TOURIST);
        int chargesBefore = gateway.successfulCharges();
        String key = Fixtures.key();
        ConfirmOrderCommand cmd = new ConfirmOrderCommand(key, Fixtures.TOURIST, x.address(), x.s().hubId(),
                List.of(new LineRequest(x.s().pho(), 2)), null, PaymentMethod.Card, "4242 4242 4242 4242", 135_000);
        List<OrderConfirmation> both = concurrently(() -> controller.confirmOrder(cmd));
        assertThat(both).allMatch(OrderConfirmation::placed);
        assertThat(both.get(0).orderId()).isEqualTo(both.get(1).orderId());
        assertThat(count("SELECT COUNT(*) FROM orders WHERE idempotency_key = ?", key)).isEqualTo(1);
        assertThat(gateway.successfulCharges()).isEqualTo(chargesBefore + 1);
        // gateway contract: a repeated capture returns the first result; another amount is rejected
        PaymentGateway.CaptureResult again = gateway.capture(key, 135_000, PaymentMethod.Card, "4242");
        assertThat(again.success()).isTrue();
        assertThat(again.providerReference()).isEqualTo(jdbc.queryForObject(
                "SELECT provider_reference FROM payment WHERE order_id = ?", String.class, both.get(0).orderId()));
        assertThat(gateway.capture(key, 1_000, PaymentMethod.Card, "4242").success()).isFalse();
        assertThat(gateway.successfulCharges()).isEqualTo(chargesBefore + 1);
    }

    @Test
    @DisplayName("T-03 PC2: a stored order line keeps the price snapshot after the menu price changes")
    void t03() {
        Setup x = normalHub(Fixtures.LOCAL);
        OrderConfirmation c = controller.confirmOrder(fx.cod(Fixtures.key(), Fixtures.LOCAL, x.address(), x.s(), 2, 135_000));
        jdbc.update("UPDATE menu_item SET price = 60000 WHERE item_id = ?", x.s().pho());
        assertThat(jdbc.queryForObject("SELECT unit_price_snapshot FROM order_line WHERE order_id = ?", Long.class, c.orderId()))
                .isEqualTo(55_000L);
        assertThat(jdbc.queryForObject("SELECT food_subtotal FROM orders WHERE order_id = ?", Long.class, c.orderId())).isEqualTo(110_000L);
    }

    @Test
    @DisplayName("T-04 PC4, A-12: a declined card capture stores no order and no payment, and the reason is shown")
    void t04() {
        Setup x = normalHub(Fixtures.TOURIST);
        String key = Fixtures.key();
        int paymentsBefore = count("SELECT COUNT(*) FROM payment");
        OrderConfirmation c = controller.confirmOrder(new ConfirmOrderCommand(key, Fixtures.TOURIST, x.address(), x.s().hubId(),
                List.of(new LineRequest(x.s().pho(), 2)), null, PaymentMethod.Card, "4000 0000 0000 0002", 135_000));
        assertThat(c.outcome()).isEqualTo(Outcome.PaymentFailed);
        assertThat(c.reasons()).anyMatch(r -> r.contains("declined"));
        assertThat(count("SELECT COUNT(*) FROM orders WHERE idempotency_key = ?", key)).isZero();
        assertThat(count("SELECT COUNT(*) FROM payment")).isEqualTo(paymentsBefore);
    }

    @Test
    @DisplayName("T-05 FR4: a hub at 10/10 refuses the order and suggests the quieter hub H2")
    void t05() {
        Scenario h1 = fx.hub(10);
        Scenario h2 = fx.hub(10);
        long a = fx.address(Fixtures.LOCAL, h1.hubId(), "1.0", h2.hubId(), "2.5");
        fx.load(h1.hubId(), a, 10);
        String key = Fixtures.key();
        OrderConfirmation c = controller.confirmOrder(fx.cod(key, Fixtures.LOCAL, a, h1, 1, 70_000));
        assertThat(c.outcome()).isEqualTo(Outcome.Refused);
        assertThat(c.reasons()).anyMatch(r -> r.contains("busy"));
        assertThat(c.alternatives()).extracting(HubOption::hubId).contains(h2.hubId()).doesNotContain(h1.hubId());
        assertThat(count("SELECT COUNT(*) FROM orders WHERE idempotency_key = ?", key)).isZero();
        assertThat(controller.listEligibleHubs(a)).filteredOn(o -> o.hubId().equals(h1.hubId()))
                .singleElement().satisfies(o -> assertThat(o.selectable()).isFalse());
    }

    @Test
    @DisplayName("T-06 PC5: voucher 10 % (max 20,000) on 110,000 gives 11,000 off and usedCount + 1")
    void t06() {
        Setup x = normalHub(Fixtures.LOCAL);
        String code = "T06" + Fixtures.key().substring(0, 6).toUpperCase();
        jdbc.update("INSERT INTO voucher (code, discount_type, discount_value, max_discount, min_subtotal, valid_from, valid_to, "
                + "usage_limit, used_count, status) VALUES (?, 'Percent', 10, 20000, 50000, DATE '2026-01-01', DATE '2027-12-31', 5, 0, 'Active')", code);
        ConfirmOrderCommand cmd = new ConfirmOrderCommand(Fixtures.key(), Fixtures.LOCAL, x.address(), x.s().hubId(),
                List.of(new LineRequest(x.s().pho(), 2)), code, PaymentMethod.Cash, null, 110_000 + 25_000 - 11_000);
        OrderConfirmation c = controller.confirmOrder(cmd);
        assertThat(c.outcome()).isEqualTo(Outcome.Placed);
        assertThat(jdbc.queryForObject("SELECT discount_amount FROM orders WHERE order_id = ?", Long.class, c.orderId())).isEqualTo(11_000L);
        assertThat(jdbc.queryForObject("SELECT discount_source FROM orders WHERE order_id = ?", String.class, c.orderId())).isEqualTo("Voucher");
        assertThat(jdbc.queryForObject("SELECT used_count FROM voucher WHERE code = ?", Integer.class, code)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders o JOIN voucher v ON v.voucher_id = o.voucher_id "
                + "WHERE o.order_id = ? AND v.code = ?", Integer.class, c.orderId(), code)).isEqualTo(1);
    }

    static <T> List<T> concurrently(Callable<T> call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<T> gated = () -> {
                start.await();
                return call.call();
            };
            Future<T> f1 = pool.submit(gated);
            Future<T> f2 = pool.submit(gated);
            start.countDown();
            return List.of(f1.get(20, TimeUnit.SECONDS), f2.get(20, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }
}
