package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.CustomerAccountController;
import com.saigonbite.ofdh.controller.CustomerAccountController.AddressForm;
import com.saigonbite.ofdh.domain.AddressType;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Customer account page (/customer/account): edit profile and manage saved delivery addresses (S2). Author: 523H0009.
 */
@Controller
@RequestMapping("/customer/account")
public class CustomerAccountView {
    private final CustomerAccountController controller;

    public CustomerAccountView(CustomerAccountController controller) {
        this.controller = controller;
    }

    @GetMapping
    public String account(CurrentUser user, Model model) {
        model.addAttribute("profile", controller.getProfile(user.accountId()));
        model.addAttribute("districts", controller.districts());
        model.addAttribute("addressTypes", AddressType.values());
        return "customer-account";
    }

    @PostMapping("/profile")
    public String updateProfile(@RequestParam String fullName,
                                @RequestParam(required = false) String vietnameseMobile,
                                @RequestParam(required = false) String nationality,
                                CurrentUser user, RedirectAttributes ra) {
        try {
            controller.updateProfile(user.accountId(), fullName, vietnameseMobile, nationality);
            ra.addFlashAttribute("message", "Your profile details were updated.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/customer/account";
    }

    @PostMapping("/addresses")
    public String addAddress(@RequestParam(required = false) String label,
                             @RequestParam String addressText,
                             @RequestParam String district,
                             @RequestParam AddressType addressType,
                             @RequestParam(required = false) String hotelName,
                             CurrentUser user, RedirectAttributes ra) {
        try {
            controller.addAddress(user.accountId(), new AddressForm(label, addressText, district, addressType, hotelName));
            ra.addFlashAttribute("message", "New delivery address added.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/customer/account";
    }

    @PostMapping("/addresses/{addressId}")
    public String updateAddress(@PathVariable Long addressId,
                                @RequestParam(required = false) String label,
                                @RequestParam String addressText,
                                @RequestParam String district,
                                @RequestParam AddressType addressType,
                                @RequestParam(required = false) String hotelName,
                                CurrentUser user, RedirectAttributes ra) {
        try {
            controller.updateAddress(user.accountId(), addressId,
                    new AddressForm(label, addressText, district, addressType, hotelName));
            ra.addFlashAttribute("message", "Delivery address updated.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/customer/account";
    }

    @PostMapping("/addresses/{addressId}/archive")
    public String archiveAddress(@PathVariable Long addressId, CurrentUser user, RedirectAttributes ra) {
        try {
            controller.archiveAddress(user.accountId(), addressId);
            ra.addFlashAttribute("message", "Delivery address removed.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/customer/account";
    }
}
