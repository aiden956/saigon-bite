package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.controller.PlaceOrderDtos.*;
import com.saigonbite.ofdh.dataaccess.*;
import com.saigonbite.ofdh.domain.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Use case controller for UC1 Place an order. Its public methods are the system operations of the UC1 SSD.
 * Author: 523H0009 (Le Duy Hai Dang).
 */
@Service
public class PlaceOrderController {
    private final OrderRepository orders;
    private final HubRepository hubs;
    private final HubMenuItemRepository hubItems;
    private final VoucherRepository vouchers;
    private final DeliveryAddressRepository addresses;
    private final DistanceProvider distances;
    private final PaymentGateway gateway;
    private final PricingPolicy pricing;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final TransactionTemplate readOnlyTx;

    public PlaceOrderController(OrderRepository orders, HubRepository hubs, HubMenuItemRepository hubItems,
                                VoucherRepository vouchers, DeliveryAddressRepository addresses, DistanceProvider distances,
                                PaymentGateway gateway, PricingPolicy pricing, Clock clock, PlatformTransactionManager txm) {
        this.orders = orders;
        this.hubs = hubs;
        this.hubItems = hubItems;
        this.vouchers = vouchers;
        this.addresses = addresses;
        this.distances = distances;
        this.gateway = gateway;
        this.pricing = pricing;
        this.clock = clock;
        this.tx = new TransactionTemplate(txm);
        this.readOnlyTx = new TransactionTemplate(txm);
        this.readOnlyTx.setReadOnly(true);
    }

    /** SSD 1: active hubs within range of the address, with their load band; busy hubs cannot be chosen (FR4, FR14). */
    public List<HubOption> listEligibleHubs(Long addressId) {
        return readOnlyTx.execute(s -> {
            List<HubOption> result = new ArrayList<>();
            for (Hub h : hubs.findActiveWithin(addressId, pricing.getMaxDistanceKm())) {
                int active = orders.countActiveByHub(h.getHubId());
                BigDecimal km = distances.distanceKm(h.getHubId(), addressId).orElseThrow();
                result.add(new HubOption(h.getHubId(), h.getName(), h.getDistrict(), km, h.loadBand(active),
                        h.loadPercent(active), h.acceptsNewOrder(active)));
            }
            return result;
        });
    }

    /** SSD 2: the menu of the chosen hub, available items only (FR1). */
    public HubMenu getHubMenu(Long hubId) {
        return readOnlyTx.execute(s -> {
            Hub hub = hubs.findById(hubId).orElseThrow(() -> new BusinessRuleException("Unknown hub."));
            List<MenuEntry> items = hubItems.findAvailableByHub(hubId).stream().map(HubMenuItem::getItem)
                    .map(m -> new MenuEntry(m.getItemId(), m.getBrand().getName(), m.getNameVi(), m.getNameEn(),
                            m.getDescription(), m.getPrice(), m.getImagePath(), m.getTags())).toList();
            return new HubMenu(hubId, hub.getName(), items);
        });
    }

    /** The payment methods offered to the owner of the address (A-06, FR6). */
    public List<PaymentMethod> paymentMethodsFor(Long customerId, Long addressId) {
        return readOnlyTx.execute(s -> {
            DeliveryAddress a = addresses.findById(addressId).filter(x -> x.belongsTo(customerId))
                    .orElseThrow(() -> new BusinessRuleException("Choose one of your saved delivery addresses."));
            return Arrays.stream(PaymentMethod.values()).filter(a.getCustomer()::mayPayWith).toList();
        });
    }

    /** SSD 3: the full price before confirmation (FR2), or the reasons the order cannot be placed. Nothing is stored. */
    public QuoteResult priceOrder(OrderDraft d) {
        return readOnlyTx.execute(s -> {
            Hub hub = hubs.findById(d.hubId()).orElseThrow(() -> new BusinessRuleException("Unknown hub."));
            Voucher v = blank(d.voucherCode()) ? null : vouchers.findByCodeIgnoreCase(d.voucherCode().trim()).orElse(null);
            Checked c = check(d.customerId(), d.addressId(), hub, d.lines(), d.voucherCode(), v);
            return new QuoteResult(c.quote, c.reasons, c.reasons.isEmpty() ? List.of() : alternatives(d.addressId(), hub));
        });
    }

    /**
     * SSD 4 confirmOrder (design sequence diagram 3.1.4): one transaction with the hub row and the voucher row locked; the
     * idempotency key is checked under the hub lock and backed by a UNIQUE constraint (PC1, NFR5).
     */
    public OrderConfirmation confirmOrder(ConfirmOrderCommand cmd) {
        try {
            return tx.execute(s -> doConfirm(cmd));
        } catch (DataIntegrityViolationException duplicate) {
            // Backstop: a concurrent submission with the same key committed first. The failed transaction is rolled
            // back; read the stored order in a new read-only transaction and return it.
            return readOnlyTx.execute(s -> orders.findByIdempotencyKey(cmd.key()).map(this::existing)
                    .orElseThrow(() -> duplicate));
        }
    }

    private OrderConfirmation doConfirm(ConfirmOrderCommand cmd) {
        Hub hub = hubs.findByIdForUpdate(cmd.hubId()).orElseThrow(() -> new BusinessRuleException("Unknown hub."));
        Optional<Order> existing = orders.findByIdempotencyKey(cmd.key());
        if (existing.isPresent()) {
            return existing(existing.get()); // double submit: same order, nothing stored twice
        }
        Voucher voucher = blank(cmd.voucherCode()) ? null : vouchers.findByCodeForUpdate(cmd.voucherCode().trim()).orElse(null);
        Checked c = check(cmd.customerId(), cmd.addressId(), hub, cmd.lines(), cmd.voucherCode(), voucher);
        if (cmd.method() == null) {
            c.reasons.add("Choose a payment method.");
        } else if (c.customer != null && !c.customer.mayPayWith(cmd.method())) {
            c.reasons.add(cmd.method() + " is not offered to " + c.customer.getCustomerType().name().toLowerCase()
                    + " customers.");
        }
        if (!c.reasons.isEmpty()) {
            return new OrderConfirmation(Outcome.Refused, null, null, 0, c.reasons, alternatives(cmd.addressId(), hub), null);
        }
        if (c.quote.total() != cmd.shownTotal()) {
            return new OrderConfirmation(Outcome.PriceChanged, null, null, c.quote.total(),
                    List.of("The price changed from " + cmd.shownTotal() + " to " + c.quote.total() + " VND. Please check it."),
                    List.of(), c.quote);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Payment payment;
        if (cmd.method() == PaymentMethod.Cash) {
            payment = CashPayment.due(c.quote.total());
        } else {
            PaymentGateway.CaptureResult r = gateway.capture(cmd.key(), c.quote.total(), cmd.method(), cmd.cardOrWalletToken());
            if (!r.success()) {
                return new OrderConfirmation(Outcome.PaymentFailed, null, null, c.quote.total(), List.of(r.message()), List.of(),
                        null); // A-12: no order and no payment are stored
            }
            payment = OnlinePayment.paid(c.quote.total(), cmd.method(), r.providerReference(), now);
        }
        Order order = Order.place(c.customer, hub, c.address, c.quote, cmd.key(), voucher, now);
        Map<Long, MenuItem> byId = new HashMap<>();
        c.items.forEach(i -> byId.put(i.getItem().getItemId(), i.getItem()));
        for (LineRequest l : cmd.lines()) {
            order.addLine(byId.get(l.itemId()), l.quantity());
        }
        order.attachPayment(payment, now);
        if (order.getVoucher() != null) {
            voucher.recordUse(); // PC5
        }
        orders.saveAndFlush(order);
        return new OrderConfirmation(Outcome.Placed, order.getOrderId(), order.getState().name(), order.getTotalDue(),
                List.of(), List.of(), null);
    }

    private OrderConfirmation existing(Order o) {
        return new OrderConfirmation(Outcome.AlreadyPlaced, o.getOrderId(), o.getState().name(), o.getTotalDue(), List.of(),
                List.of(), null);
    }

    /** The checks shared by priceOrder and confirmOrder (activity diagram 2.2.1). */
    private Checked check(Long customerId, Long addressId, Hub hub, List<LineRequest> lines, String voucherCode, Voucher v) {
        Checked c = new Checked();
        c.address = addresses.findById(addressId).orElse(null);
        if (c.address == null || !c.address.belongsTo(customerId)) {
            c.reasons.add("Choose one of your saved delivery addresses.");
            return c;
        }
        c.customer = c.address.getCustomer();
        int active = orders.countActiveByHub(hub.getHubId());
        if (hub.getStatus() != HubStatus.Active) {
            c.reasons.add(hub.getName() + " is not taking orders at the moment.");
        } else if (!hub.acceptsNewOrder(active)) {
            c.reasons.add(hub.getName() + " is busy (" + active + " of " + hub.getMaxActiveOrders()
                    + " orders in the kitchen). Please choose a quieter hub.");
        }
        BigDecimal km = distances.distanceKm(hub.getHubId(), addressId).orElse(null);
        if (km == null || !pricing.withinRange(km)) {
            c.reasons.add("The address is beyond the " + pricing.getMaxDistanceKm() + " km delivery limit of " + hub.getName() + ".");
        }
        List<LineRequest> wanted = lines == null ? List.of() : lines.stream().filter(l -> l.quantity() > 0).toList();
        if (wanted.isEmpty()) {
            c.reasons.add("Add at least one item.");
        }
        c.items = wanted.isEmpty() ? List.of()
                : hubItems.findByHubAndItems(hub.getHubId(), wanted.stream().map(LineRequest::itemId).toList());
        for (LineRequest l : wanted) {
            Optional<HubMenuItem> hmi = c.items.stream().filter(i -> i.getItem().getItemId().equals(l.itemId())).findFirst();
            if (hmi.isEmpty() || !hmi.get().isAvailable()) {
                c.reasons.add(hmi.map(i -> i.getItem().getNameEn()).orElse("Item " + l.itemId())
                        + " is not available at " + hub.getName() + ".");
            }
        }
        if (!blank(voucherCode) && v == null) {
            c.reasons.add("Voucher " + voucherCode.trim() + " does not exist.");
        }
        if (!c.reasons.isEmpty()) {
            return c;
        }
        long subtotal = wanted.stream().mapToLong(l -> c.items.stream().filter(i -> i.getItem().getItemId().equals(l.itemId()))
                .findFirst().orElseThrow().getItem().getPrice() * l.quantity()).sum();
        if (v != null) {
            String invalid = v.reasonInvalid(subtotal, LocalDate.now(clock));
            if (invalid != null) {
                c.reasons.add(invalid);
                return c;
            }
        }
        c.quote = pricing.quote(c.items, wanted, km, v, hub.isQuiet(active));
        return c;
    }

    /** FR4: other eligible hubs that can take the order now, nearest first. */
    private List<HubOption> alternatives(Long addressId, Hub current) {
        if (addressId == null) return List.of();
        return listEligibleHubs(addressId).stream()
                .filter(o -> o.selectable() && !o.hubId().equals(current.getHubId())).toList();
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static final class Checked {
        final List<String> reasons = new ArrayList<>();
        Customer customer;
        DeliveryAddress address;
        List<HubMenuItem> items = List.of();
        PriceQuote quote;
    }
}
