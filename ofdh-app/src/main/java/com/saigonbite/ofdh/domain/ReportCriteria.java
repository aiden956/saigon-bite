package com.saigonbite.ofdh.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** What the manager asked for (UC4). Author: 523H0009. */
public record ReportCriteria(ReportType type, List<Long> hubIds, LocalDate from, LocalDate to) implements java.io.Serializable {
    /** A-17: a period is at most 92 days. */
    public static final int MAX_DAYS = 92;

    public ReportCriteria {
        hubIds = hubIds == null ? List.of() : List.copyOf(hubIds);
    }

    /** UC4 exception 1: from <= to, at most 92 days, not in the future, at least one hub. */
    public List<String> validate(LocalDate today) {
        List<String> errors = new ArrayList<>();
        if (type == null) errors.add("Choose a report type.");
        if (hubIds.isEmpty()) errors.add("Choose at least one hub.");
        if (from == null || to == null) {
            errors.add("Choose the start and end dates.");
            return errors;
        }
        if (from.isAfter(to)) errors.add("The start date must not be after the end date.");
        if (to.isAfter(today)) errors.add("The period cannot end in the future.");
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) errors.add("The period can be at most " + MAX_DAYS + " days.");
        return errors;
    }
}
