package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.config.WebConfig;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Puts the signed-in user into every page model for the app bar (name, role, navigation). Author: 523H0009. */
@ControllerAdvice
public class CurrentUserAdvice {
    @ModelAttribute("currentUser")
    public CurrentUser currentUser() {
        return WebConfig.currentUser();
    }
}
