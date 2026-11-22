package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.KitchenController;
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

    public KitchenQueueView(KitchenController controller) {
        this.controller = controller;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public String queue(@SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, Model model) {
        model.addAttribute("rows", controller.queue(user.hubId()));
        model.addAttribute("menu", controller.menu(user.hubId()));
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
