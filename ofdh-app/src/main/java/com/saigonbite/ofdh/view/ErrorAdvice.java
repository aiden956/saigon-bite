package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.domain.BusinessRuleException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** A refused business rule goes back to the page it came from with the reasons (showError). Author: 523H0009. */
@ControllerAdvice
public class ErrorAdvice {
    @ExceptionHandler(BusinessRuleException.class)
    public String refused(BusinessRuleException e, HttpServletRequest req, RedirectAttributes ra) {
        ra.addFlashAttribute("errors", e.getReasons());
        String back = req.getHeader("Referer");
        return "redirect:" + (back != null && !back.isBlank() ? back : "/");
    }
}
