package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.CatalogAdminController;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import com.saigonbite.ofdh.domain.DiscountType;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Admin Voucher management (/admin/vouchers). Author: 523H0009.
 */
@Controller
@RequestMapping("/admin/vouchers")
public class VoucherAdminView {
    private final CatalogAdminController controller;

    public VoucherAdminView(CatalogAdminController controller) {
        this.controller = controller;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("vouchers", controller.listVouchers());
        model.addAttribute("discountTypes", DiscountType.values());
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("nextYear", LocalDate.now().plusMonths(6));
        return "admin-vouchers";
    }

    @PostMapping
    public String create(@RequestParam String code, @RequestParam DiscountType discountType,
                         @RequestParam long discountValue, @RequestParam long maxDiscount,
                         @RequestParam long minSubtotal,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validFrom,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validTo,
                         @RequestParam int usageLimit, RedirectAttributes ra) {
        try {
            controller.createVoucher(code, discountType, discountValue, maxDiscount, minSubtotal, validFrom, validTo, usageLimit);
            ra.addFlashAttribute("message", "Voucher '" + code.trim().toUpperCase() + "' created.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/vouchers";
    }

    @PostMapping("/{voucherId}")
    public String update(@PathVariable Long voucherId, @RequestParam DiscountType discountType,
                         @RequestParam long discountValue, @RequestParam long maxDiscount,
                         @RequestParam long minSubtotal,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validFrom,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validTo,
                         @RequestParam int usageLimit, RedirectAttributes ra) {
        try {
            controller.updateVoucher(voucherId, discountType, discountValue, maxDiscount, minSubtotal, validFrom, validTo, usageLimit);
            ra.addFlashAttribute("message", "Voucher updated.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/vouchers";
    }

    @PostMapping("/{voucherId}/status")
    public String setStatus(@PathVariable Long voucherId, @RequestParam boolean active, RedirectAttributes ra) {
        try {
            controller.setVoucherStatus(voucherId, active);
            ra.addFlashAttribute("message", active ? "Voucher activated." : "Voucher archived.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/vouchers";
    }
}
