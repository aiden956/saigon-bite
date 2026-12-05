package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.config.WebConfig;
import com.saigonbite.ofdh.controller.RegistrationController;
import com.saigonbite.ofdh.controller.RegistrationController.Registered;
import com.saigonbite.ofdh.controller.RegistrationForm;
import com.saigonbite.ofdh.domain.AddressType;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Boundary of S2 customer registration (US-11): the form sends registerCustomer to RegistrationController. After a
 * successful registration the customer signs in with the new password, which goes through the normal BCrypt check.
 * Author: 523H0009 (Le Duy Hai Dang).
 */
@Controller
public class RegistrationView {
    private final RegistrationController controller;

    public RegistrationView(RegistrationController controller) {
        this.controller = controller;
    }

    @GetMapping("/register")
    public String form(Model model) {
        if (WebConfig.currentUser() != null) {
            return "redirect:/";
        }
        return page(model, new RegistrationForm());
    }

    @PostMapping("/register")
    public String register(@ModelAttribute("form") RegistrationForm form, Model model, RedirectAttributes ra) {
        try {
            Registered r = controller.registerCustomer(form);
            ra.addFlashAttribute("registeredEmail", r.email());
            return "redirect:/login";
        } catch (BusinessRuleException e) {
            form.clearPasswords();
            model.addAttribute("errors", e.getReasons()); // showErrors: nothing saved, details kept
            return page(model, form);
        }
    }

    private String page(Model model, RegistrationForm form) {
        model.addAttribute("form", form);
        model.addAttribute("districts", controller.districts());
        model.addAttribute("addressTypes", AddressType.values());
        model.addAttribute("minPassword", RegistrationController.MIN_PASSWORD);
        return "register";
    }
}
