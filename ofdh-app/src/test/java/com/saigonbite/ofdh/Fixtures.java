package com.saigonbite.ofdh;

import com.saigonbite.ofdh.controller.KitchenController;
import com.saigonbite.ofdh.controller.PlaceOrderController;
import com.saigonbite.ofdh.controller.PlaceOrderDtos.ConfirmOrderCommand;
import com.saigonbite.ofdh.controller.PlaceOrderDtos.OrderConfirmation;
import com.saigonbite.ofdh.dataaccess.*;
import com.saigonbite.ofdh.domain.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Test data builder. Every test creates its own hubs, brands, items and addresses with unique names, so the tests do not
 * depend on each other or on the demo data (seeded customers 9 = local, 10 = tourist; shippers 7 and 8; admin 1).
 * Author: 523H0009.
 */
@Component
public class Fixtures {
    public static final long LOCAL = 9L, TOURIST = 10L, SHIPPER_A = 7L, SHIPPER_B = 8L, ADMIN = 1L;
    private static final AtomicInteger SEQ = new AtomicInteger();

    final JdbcTemplate jdbc;
    final HubRepository hubs;
    final BrandRepository brands;
    final TransactionTemplate tx;
    final PlaceOrderController placeOrder;
    final KitchenController kitchen;

    public Fixtures(JdbcTemplate jdbc, HubRepository hubs, BrandRepository brands, TransactionTemplate tx,
                    PlaceOrderController placeOrder, KitchenController kitchen) {
        this.jdbc = jdbc;
        this.hubs = hubs;
        this.brands = brands;
        this.tx = tx;
        this.placeOrder = placeOrder;
        this.kitchen = kitchen;
    }

    /** A hub with one brand and the item "Pho bo" at VND 55,000 (plus "Banh mi" at 35,000), all available. */
    public Scenario hub(int capacity) {
        int n = SEQ.incrementAndGet();
        long brandId = insertKey("INSERT INTO brand (name, cuisine, status) VALUES (?, 'Test', 'Active')", "Test Brand " + n + "-" + uuid());
        long pho = insertKey("INSERT INTO menu_item (brand_id, name_vi, name_en, price, status) VALUES (?, 'Phở bò', 'Pho bo', 55000, 'Active')", brandId);
        long banhMi = insertKey("INSERT INTO menu_item (brand_id, name_vi, name_en, price, status) VALUES (?, 'Bánh mì', 'Banh mi', 35000, 'Active')", brandId);
        Long hubId = tx.execute(s -> {
            HubForm f = new HubForm("Test Hub " + n + "-" + uuid(), "District 1", "1 Test Street", capacity, LocalTime.of(0, 0),
                    LocalTime.of(23, 59), List.of(brandId));
            return hubs.save(Hub.create(f, brands.findAllActiveById(List.of(brandId)), ADMIN, LocalDateTime.now())).getHubId();
        });
        for (long item : List.of(pho, banhMi)) {
            jdbc.update("INSERT INTO hub_menu_item (hub_id, item_id, is_available, updated_at) VALUES (?, ?, TRUE, LOCALTIMESTAMP)", hubId, item);
        }
        return new Scenario(hubId, brandId, pho, banhMi);
    }

    /** A new saved address of the customer, at the given distance from each hub. */
    public long address(long customerId, Object... hubAndKm) {
        long addressId = insertKey("INSERT INTO delivery_address (customer_id, label, address_text, district, address_type, status) "
                + "VALUES (?, 'Test', '9 Test Road', 'District 1', 'Home', 'Active')", customerId);
        for (int i = 0; i < hubAndKm.length; i += 2) {
            jdbc.update("INSERT INTO hub_address_distance (hub_id, address_id, distance_km) VALUES (?, ?, ?)", hubAndKm[i], addressId,
                    new BigDecimal(hubAndKm[i + 1].toString()));
        }
        return addressId;
    }

    /** Puts n Accepted orders in the hub's kitchen, so its load is n (A-03). */
    public void load(long hubId, long addressId, int n) {
        for (int i = 0; i < n; i++) {
            long orderId = insertKey("INSERT INTO orders (idempotency_key, customer_id, hub_id, address_id, state, placed_at, accepted_at, "
                    + "distance_km, delivery_address_snapshot, food_subtotal, delivery_fee, discount_amount, discount_source, total_due) "
                    + "VALUES (?, 9, ?, ?, 'Accepted', LOCALTIMESTAMP, LOCALTIMESTAMP, 1.0, 'x', 50000, 15000, 0, 'None', 65000)",
                    "load-" + uuid(), hubId, addressId);
            jdbc.update("INSERT INTO payment (order_id, payment_type, amount, status, created_at) VALUES (?, 'CASH', 65000, 'Due', LOCALTIMESTAMP)", orderId);
        }
    }

    public ConfirmOrderCommand cod(String key, long customerId, long addressId, Scenario s, int qty, long shownTotal) {
        return new ConfirmOrderCommand(key, customerId, addressId, s.hubId(), List.of(new LineRequest(s.pho(), qty)), null,
                PaymentMethod.Cash, null, shownTotal);
    }

    /** Places a COD order of 2 x Pho bo and moves it to Ready through the kitchen (S1). */
    public long readyOrder(Scenario s, long addressId, long shownTotal) {
        OrderConfirmation c = placeOrder.confirmOrder(cod(key(), LOCAL, addressId, s, 2, shownTotal));
        if (!c.placed()) throw new IllegalStateException(c.reasons().toString());
        kitchen.accept(c.orderId(), s.hubId());
        kitchen.startPreparing(c.orderId(), s.hubId());
        kitchen.markReady(c.orderId(), s.hubId());
        return c.orderId();
    }

    public long insertKey(String sql, Object... args) {
        org.springframework.jdbc.support.GeneratedKeyHolder kh = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, kh);
        return ((Number) kh.getKeys().values().iterator().next()).longValue();
    }

    public static String key() {
        return UUID.randomUUID().toString();
    }

    private static String uuid() {
        return UUID.randomUUID().toString().substring(0, 6);
    }

    public record Scenario(long hubId, long brandId, long pho, long banhMi) {}
}
