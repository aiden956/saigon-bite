package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.config.SecurityConfig;
import com.saigonbite.ofdh.config.WebConfig;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Production sign-in page (/login). Posts e-mail and password to /signin for Spring Security BCrypt verification.
 * Author: 523H0009.
 */
@Controller
public class SignInView {
    @GetMapping("/login")
    public String login(@RequestParam(required = false) String next, Model model) {
        CurrentUser user = WebConfig.currentUser();
        if (user != null && SecurityConfig.homeOf(user.role()).isPresent()) {
            return "redirect:" + SecurityConfig.homeOf(user.role()).get();
        }
        model.addAttribute("next", next);
        return "login";
    }
}
