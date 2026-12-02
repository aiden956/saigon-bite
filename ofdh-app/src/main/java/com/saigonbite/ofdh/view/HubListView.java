package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.HubAdminController;
import com.saigonbite.ofdh.domain.HubStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Boundary for UC3: the hub list with a status filter (listHubs). Author: 523H0009 (Le Duy Hai Dang). */
@Controller
public class HubListView {
    private final HubAdminController controller;

    public HubListView(HubAdminController controller) {
        this.controller = controller;
    }

    @GetMapping("/admin/hubs")
    public String list(@RequestParam(required = false) HubStatus status, Model model) {
        model.addAttribute("rows", controller.listHubs(status)); // showHubs
        model.addAttribute("all", status == null ? model.getAttribute("rows") : controller.listHubs(null)); // summary cards
        model.addAttribute("status", status);
        model.addAttribute("statuses", HubStatus.values());
        return "hub-list";
    }
}
