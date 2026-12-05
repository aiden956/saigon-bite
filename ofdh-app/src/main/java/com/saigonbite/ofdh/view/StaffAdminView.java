package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.CatalogAdminController;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import com.saigonbite.ofdh.domain.StaffRole;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Admin Staff account management (/admin/staff). Author: 523H0009.
 */
@Controller
@RequestMapping("/admin/staff")
public class StaffAdminView {
    private final CatalogAdminController controller;

    public StaffAdminView(CatalogAdminController controller) {
        this.controller = controller;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("staff", controller.listStaff());
        model.addAttribute("roles", StaffRole.values());
        model.addAttribute("hubs", controller.listHubs());
        return "admin-staff";
    }

    @PostMapping
    public String create(@RequestParam StaffRole staffRole, @RequestParam String fullName,
                         @RequestParam String email, @RequestParam String password,
                         @RequestParam(required = false) Long hubId,
                         @RequestParam(required = false) String vehiclePlate, RedirectAttributes ra) {
        try {
            controller.createStaff(staffRole, fullName, email, password, hubId, vehiclePlate);
            ra.addFlashAttribute("message", staffRole + " account created for " + fullName.trim() + ".");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/staff";
    }

    @PostMapping("/{accountId}")
    public String update(@PathVariable Long accountId, @RequestParam String fullName,
                         @RequestParam(required = false) Long hubId,
                         @RequestParam(required = false) String vehiclePlate, RedirectAttributes ra) {
        try {
            controller.updateStaff(accountId, fullName, hubId, vehiclePlate);
            ra.addFlashAttribute("message", "Staff account updated.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/staff";
    }

    @PostMapping("/{accountId}/status")
    public String setStatus(@PathVariable Long accountId, @RequestParam boolean active,
                            CurrentUser user, RedirectAttributes ra) {
        try {
            controller.setStaffStatus(accountId, active, user.accountId());
            ra.addFlashAttribute("message", active ? "Staff account reactivated." : "Staff account archived.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/staff";
    }
}
