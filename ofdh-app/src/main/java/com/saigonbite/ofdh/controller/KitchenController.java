package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.dataaccess.HubMenuItemRepository;
import com.saigonbite.ofdh.dataaccess.HubRepository;
import com.saigonbite.ofdh.dataaccess.OrderRepository;
import com.saigonbite.ofdh.domain.*;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Support flow S1 Kitchen handling, built as a simple screen so that UC1 and UC2 meet in one working system (R6).
 * The hub is the signed-in kitchen staff member's own hub. Author: 523H0009.
 */
@Service
@Transactional
public class KitchenController {
    public record QueueRow(Long orderId, OrderState state, String placedAt, String items, long totalDue, PaymentMethod method) {}

    private final OrderRepository orders;
    private final HubRepository hubs;
    private final HubMenuItemRepository hubItems;
    private final Clock clock;

    public KitchenController(OrderRepository orders, HubRepository hubs, HubMenuItemRepository hubItems, Clock clock) {
        this.orders = orders;
        this.hubs = hubs;
        this.hubItems = hubItems;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<QueueRow> queue(Long hubId) {
        return orders.findByHubAndStates(hubId, EnumSet.of(OrderState.PendingKitchen, OrderState.Accepted, OrderState.Preparing,
                OrderState.Ready)).stream().map(o -> new QueueRow(o.getOrderId(), o.getState(),
                o.getPlacedAt().toLocalTime().toString(), o.getLines().stream()
                .map(l -> l.getQuantity() + " x " + l.getItemNameSnapshot()).reduce((a, b) -> a + ", " + b).orElse(""),
                o.getTotalDue(), o.getPayment().getMethod())).toList();
    }

    @Transactional(readOnly = true)
    public List<HubMenuItem> menu(Long hubId) {
        return hubItems.findAllByHub(hubId);
    }

    /** Accept takes a capacity slot, so it is refused when the hub is at capacity (A-03). */
    public void accept(Long orderId, Long hubId) {
        Hub hub = hubs.findByIdForUpdate(hubId).orElseThrow();
        Order o = own(orderId, hubId);
        int active = orders.countActiveByHub(hubId);
        if (active >= hub.getMaxActiveOrders()) {
            throw new BusinessRuleException("The hub is at capacity (" + active + "/" + hub.getMaxActiveOrders()
                    + "). Mark an order ready first.");
        }
        o.markAccepted(now());
    }

    public void reject(Long orderId, Long hubId, String reason) {
        own(orderId, hubId).markRejected(reason, now());
    }

    public void startPreparing(Long orderId, Long hubId) {
        own(orderId, hubId).markPreparing(now());
    }

    public void markReady(Long orderId, Long hubId) {
        own(orderId, hubId).markReady(now());
    }

    public void setAvailability(Long hubId, Long itemId, boolean available) {
        hubItems.findById(new HubMenuItem.Key(hubId, itemId)).orElseThrow(() -> new BusinessRuleException("Unknown item."))
                .setAvailability(available, now());
    }

    private Order own(Long orderId, Long hubId) {
        Order o = orders.findByIdForUpdate(orderId).orElseThrow(() -> new BusinessRuleException("Unknown order."));
        if (!o.getHub().getHubId().equals(hubId)) throw new BusinessRuleException("This order belongs to another hub.");
        return o;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
