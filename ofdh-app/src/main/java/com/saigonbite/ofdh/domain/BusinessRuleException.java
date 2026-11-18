package com.saigonbite.ofdh.domain;

import java.util.List;

/** A business rule refused the request; the messages are shown to the user and nothing is stored. Author: 523H0009. */
public class BusinessRuleException extends RuntimeException {
    private final List<String> reasons;

    public BusinessRuleException(String reason) {
        this(List.of(reason));
    }

    public BusinessRuleException(List<String> reasons) {
        super(String.join("; ", reasons));
        this.reasons = List.copyOf(reasons);
    }

    public List<String> getReasons() {
        return reasons;
    }
}
