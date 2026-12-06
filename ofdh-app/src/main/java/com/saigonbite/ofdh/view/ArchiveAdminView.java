package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.ArchiveController;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Admin Order Archiving screen (/admin/archive) for S4 (FR24). Author: 523H0009.
 */
@Controller
@RequestMapping("/admin/archive")
public class ArchiveAdminView {
    private final ArchiveController archive;

    public ArchiveAdminView(ArchiveController archive) {
        this.archive = archive;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("summary", archive.summary());
        return "admin-archive";
    }

    @PostMapping("/run")
    public String runNow(@RequestParam(required = false) Integer days, RedirectAttributes ra) {
        try {
            int window = days == null ? archive.retentionDays() : days;
            int archived = archive.archiveOlderThan(window);
            if (archived == 0) {
                ra.addFlashAttribute("message", "No closed orders older than " + window + " days needed archiving.");
            } else {
                ra.addFlashAttribute("message", "Archived " + archived + " closed order(s) older than " + window + " days.");
            }
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/archive";
    }
}
