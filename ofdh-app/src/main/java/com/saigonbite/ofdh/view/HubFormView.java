package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.HubAdminController;
import com.saigonbite.ofdh.controller.HubAdminDtos.HubDetail;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import com.saigonbite.ofdh.domain.HubForm;
import com.saigonbite.ofdh.domain.HubStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Boundary for UC3: create, view, edit, pause/resume and archive one hub. Author: 523H0009 (Le Duy Hai Dang). */
@Controller
@RequestMapping("/admin/hubs")
public class HubFormView {
    private final HubAdminController controller;

    public HubFormView(HubAdminController controller) {
        this.controller = controller;
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        return form(model, new HubForm(), null);
    }

    @PostMapping("/new")
    public String create(@ModelAttribute("form") HubForm form, @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user,
                         Model model, RedirectAttributes ra) {
        try {
            HubDetail d = controller.createHub(form, user.accountId());
            ra.addFlashAttribute("message", "Hub \"" + d.name() + "\" created as " + d.status() + ".");
            return "redirect:/admin/hubs/" + d.hubId();
        } catch (BusinessRuleException e) {
            model.addAttribute("errors", e.getReasons()); // showErrors: nothing saved, details kept
            return form(model, form, null);
        }
    }

    @GetMapping("/{hubId}")
    public String view(@PathVariable Long hubId, Model model) {
        HubDetail d = controller.getHub(hubId); // showHub
        return form(model, d.form(), d);
    }

    @PostMapping("/{hubId}")
    public String update(@PathVariable Long hubId, @ModelAttribute("form") HubForm form,
                         @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, Model model, RedirectAttributes ra) {
        try {
            HubDetail d = controller.updateHub(hubId, form, user.accountId());
            ra.addFlashAttribute("message", "Settings saved.");
            ra.addFlashAttribute("warnings", d.warnings()); // showWarnings
            return "redirect:/admin/hubs/" + hubId;
        } catch (BusinessRuleException e) {
            model.addAttribute("errors", e.getReasons());
            return form(model, form, controller.getHub(hubId));
        }
    }

    @PostMapping("/{hubId}/{action}")
    public String status(@PathVariable Long hubId, @PathVariable String action,
                         @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, RedirectAttributes ra) {
        HubDetail d = switch (action) {
            case "pause" -> controller.setHubStatus(hubId, HubStatus.Paused, user.accountId());
            case "resume" -> controller.setHubStatus(hubId, HubStatus.Active, user.accountId());
            case "archive" -> controller.archiveHub(hubId, user.accountId());
            default -> throw new IllegalArgumentException(action);
        };
        ra.addFlashAttribute("message", "\"" + d.name() + "\" is now " + d.status() + ".");
        return "redirect:/admin/hubs/" + hubId;
    }

    private String form(Model model, HubForm form, HubDetail detail) {
        model.addAttribute("form", form);
        model.addAttribute("detail", detail);
        model.addAttribute("brands", controller.activeBrands());
        return "hub-form";
    }
}
