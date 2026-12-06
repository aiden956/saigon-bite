package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.OrderSupportController;
import com.saigonbite.ofdh.controller.OrderSupportController.ComplaintRow;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import com.saigonbite.ofdh.domain.ComplaintStatus;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Office Staff portal (/office): review customer & system complaints, issue online refunds, and settle COD
 * discrepancies (S3, US-08). Author: 523H0009.
 */
@Controller
@RequestMapping("/office")
public class OfficeReviewView {
    private final OrderSupportController support;

    public OfficeReviewView(OrderSupportController support) {
        this.support = support;
    }

    @GetMapping
    public String dashboard(@RequestParam(required = false, defaultValue = "Open") String filter, Model model) {
        ComplaintStatus statusFilter = switch (filter) {
            case "Open" -> ComplaintStatus.Open;
            case "Approved" -> ComplaintStatus.Approved;
            case "Declined" -> ComplaintStatus.Declined;
            default -> null;
        };
        List<ComplaintRow> all = support.listComplaints(null);
        List<ComplaintRow> shown = statusFilter == null ? all
                : all.stream().filter(c -> c.status() == statusFilter).toList();
        var pendingRefunds = support.listPendingRefundOrders();

        model.addAttribute("filter", filter);
        model.addAttribute("complaints", shown);
        model.addAttribute("pendingRefunds", pendingRefunds);
        model.addAttribute("openCount", all.stream().filter(c -> c.status() == ComplaintStatus.Open).count());
        model.addAttribute("discrepancyCount", all.stream().filter(c -> c.status() == ComplaintStatus.Open && c.isCodDiscrepancy()).count());
        model.addAttribute("resolvedCount", all.stream().filter(c -> c.status() != ComplaintStatus.Open).count());
        return "office";
    }

    @PostMapping("/complaints/{complaintId}/approve")
    public String approve(@PathVariable Long complaintId,
                          @RequestParam(required = false) Long refundAmount,
                          @RequestParam String reason,
                          CurrentUser user, RedirectAttributes ra) {
        try {
            support.approveComplaint(complaintId, user.accountId(), refundAmount, reason);
            ra.addFlashAttribute("message", "Complaint #" + complaintId + " approved and recorded.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/office";
    }

    @PostMapping("/complaints/{complaintId}/decline")
    public String decline(@PathVariable Long complaintId,
                          @RequestParam String reason,
                          CurrentUser user, RedirectAttributes ra) {
        try {
            support.declineComplaint(complaintId, user.accountId(), reason);
            ra.addFlashAttribute("message", "Complaint #" + complaintId + " declined with recorded reason.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/office";
    }

    @PostMapping("/refunds/{orderId}")
    public String processRefund(@PathVariable Long orderId, @RequestParam String reason,
                                CurrentUser user, RedirectAttributes ra) {
        try {
            var r = support.processPendingRefund(orderId, user.accountId(), reason);
            ra.addFlashAttribute("message", "Refund of " + String.format("%,d", r.getAmount()) + " VND completed for order #" + orderId + ".");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/office";
    }
}
