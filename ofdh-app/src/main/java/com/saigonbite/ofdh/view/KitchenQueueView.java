package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.KitchenController;
import com.saigonbite.ofdh.dataaccess.HubRepository;
import com.saigonbite.ofdh.dataaccess.OrderRepository;
import com.saigonbite.ofdh.domain.Hub;
import com.saigonbite.ofdh.domain.LoadBand;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Boundary for the S1 support flow (kitchen queue and item availability). Author: 523H0009. */
@Controller
@RequestMapping("/kitchen")
public class KitchenQueueView {
    private final KitchenController controller;
    private final HubRepository hubs;
    private final OrderRepository orders;

    /** The capacity bar at the top of the kitchen display: accepted + preparing orders against the hub capacity (A-03). */
    public record KitchenLoad(String hubName, int activeOrders, int capacity, LoadBand loadBand, int loadPercent) {}

    public KitchenQueueView(KitchenController controller, HubRepository hubs, OrderRepository orders) {
        this.controller = controller;
        this.hubs = hubs;
        this.orders = orders;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public String queue(@SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, Model model) {
        model.addAttribute("rows", controller.queue(user.hubId()));
        model.addAttribute("menu", controller.menu(user.hubId()));
        Hub hub = hubs.findById(user.hubId()).orElseThrow();
        int active = orders.countActiveByHub(hub.getHubId());
        model.addAttribute("load", new KitchenLoad(hub.getName(), active, hub.getMaxActiveOrders(), hub.loadBand(active),
                hub.loadPercent(active)));
        return "kitchen";
    }

    @PostMapping("/orders/{orderId}/{action}")
    public String act(@PathVariable Long orderId, @PathVariable String action, @RequestParam(required = false) String reason,
                      @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, RedirectAttributes ra) {
        switch (action) {
            case "accept" -> controller.accept(orderId, user.hubId());
            case "reject" -> controller.reject(orderId, user.hubId(), reason);
            case "prepare" -> controller.startPreparing(orderId, user.hubId());
            case "ready" -> controller.markReady(orderId, user.hubId());
            default -> throw new IllegalArgumentException(action);
        }
        ra.addFlashAttribute("message", "Order #" + orderId + ": " + action + " done.");
        return "redirect:/kitchen";
    }

    @PostMapping("/items/{itemId}")
    public String availability(@PathVariable Long itemId, @RequestParam boolean available,
                               @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, RedirectAttributes ra) {
        controller.setAvailability(user.hubId(), itemId, available);
        ra.addFlashAttribute("message", "Availability updated.");
        return "redirect:/kitchen";
    }
}
