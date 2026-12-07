package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.DeliveryController;
import com.saigonbite.ofdh.controller.KitchenController;
import com.saigonbite.ofdh.dataaccess.OrderRepository;
import com.saigonbite.ofdh.domain.Order;
import com.saigonbite.ofdh.domain.OrderState;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * Lightweight JSON polling endpoints for real-time order tracking (Customer), live KDS queue (Kitchen), and live ready
 * deliveries feed (Shipper). Role guards are enforced by SecurityConfig (NFR2). Author: 523H0009.
 */
@RestController
@RequestMapping("/api")
public class LiveStatusApi {
    private final OrderRepository orders;
    private final KitchenController kitchen;
    private final DeliveryController delivery;

    public LiveStatusApi(OrderRepository orders, KitchenController kitchen, DeliveryController delivery) {
        this.orders = orders;
        this.kitchen = kitchen;
        this.delivery = delivery;
    }

    public record OrderStatusDto(Long orderId, String state, String paymentStatus, boolean open) {}

    public record QueueSummaryDto(Long hubId, long pendingCount, long activeCount, int totalOpen, String signature) {}

    public record ReadySummaryDto(int readyCount, String signature) {}

    @GetMapping("/customer/orders/{orderId}/status")
    @Transactional(readOnly = true)
    public OrderStatusDto customerOrderStatus(@PathVariable Long orderId, CurrentUser user) {
        Order o = orders.findById(orderId)
                .filter(x -> x.getCustomer().getAccountId().equals(user.accountId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new OrderStatusDto(o.getOrderId(), o.getState().name(), o.getPayment().getStatus().name(), o.isOpen());
    }

    @GetMapping("/kitchen/queue/summary")
    @Transactional(readOnly = true)
    public QueueSummaryDto kitchenQueueSummary(CurrentUser user) {
        Long hubId = user.hubId();
        var rows = kitchen.queue(hubId);
        long pending = rows.stream().filter(r -> r.state() == OrderState.PendingKitchen).count();
        long active = rows.stream().filter(r -> r.state() == OrderState.Accepted || r.state() == OrderState.Preparing).count();
        String sig = rows.stream().map(r -> r.orderId() + ":" + r.state().name()).collect(Collectors.joining(","));
        return new QueueSummaryDto(hubId, pending, active, rows.size(), sig);
    }

    @GetMapping("/shipper/ready/summary")
    @Transactional(readOnly = true)
    public ReadySummaryDto shipperReadySummary(CurrentUser user) {
        var ready = delivery.listReadyOrders(user.accountId());
        String sig = ready.stream().map(r -> String.valueOf(r.orderId())).collect(Collectors.joining(","));
        return new ReadySummaryDto(ready.size(), sig);
    }
}
