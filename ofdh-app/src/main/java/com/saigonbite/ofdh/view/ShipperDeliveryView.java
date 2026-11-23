package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.DeliveryController;
import com.saigonbite.ofdh.controller.DeliveryDtos.DeliveryOutcome;
import com.saigonbite.ofdh.domain.FailureReason;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Boundary for UC2. Buttons map to the SSD messages claimOrder, confirmPickup, confirmDelivery and reportFailure.
 * The shipper ID is read from the session only (T-17). Author: 523H0009 (Le Duy Hai Dang).
 */
@Controller
@RequestMapping("/shipper")
public class ShipperDeliveryView {
    private final DeliveryController controller;

    public ShipperDeliveryView(DeliveryController controller) {
        this.controller = controller;
    }

    @GetMapping
    public String page(@SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, Model model) {
        model.addAttribute("ready", controller.listReadyOrders(user.accountId())); // showReadyOrders
        model.addAttribute("mine", controller.myDeliveries(user.accountId()));
        model.addAttribute("reasons", FailureReason.values());
        return "shipper";
    }

    @PostMapping("/orders/{orderId}/claim")
    public String claim(@PathVariable Long orderId, @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user,
                        RedirectAttributes ra) {
        var info = controller.claimOrder(orderId, user.accountId());
        ra.addFlashAttribute("message", "You claimed order #" + info.orderId() + ". Go to " + info.hubName() + " to pick it up.");
        return "redirect:/shipper";
    }

    @PostMapping("/deliveries/{deliveryId}/pickup")
    public String pickup(@PathVariable Long deliveryId, @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user,
                         RedirectAttributes ra) {
        var info = controller.confirmPickup(deliveryId, user.accountId());
        ra.addFlashAttribute("message", "Order #" + info.orderId() + " picked up.");
        return "redirect:/shipper";
    }

    @PostMapping("/deliveries/{deliveryId}/deliver")
    public String deliver(@PathVariable Long deliveryId, @RequestParam(required = false) Long cash,
                          @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, RedirectAttributes ra) {
        DeliveryOutcome o = controller.confirmDelivery(deliveryId, user.accountId(), cash);
        ra.addFlashAttribute(o.discrepancy() ? "warning" : "message",
                "Order #" + o.orderId() + ": " + o.message() + " Receipt " + o.receiptNo() + ".");
        return "redirect:/shipper";
    }

    @PostMapping("/deliveries/{deliveryId}/fail")
    public String fail(@PathVariable Long deliveryId, @RequestParam FailureReason reason, @RequestParam(required = false) String note,
                       @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, RedirectAttributes ra) {
        DeliveryOutcome o = controller.reportFailure(deliveryId, user.accountId(), reason, note);
        ra.addFlashAttribute("warning", "Order #" + o.orderId() + ": " + o.message());
        return "redirect:/shipper";
    }
}
