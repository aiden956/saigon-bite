package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.dataaccess.HubRepository;
import com.saigonbite.ofdh.domain.*;
import com.saigonbite.ofdh.view.CsvExporter;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case controller for UC4 Produce management reports. Author: 523H0009 (Le Duy Hai Dang). */
@Service
public class ReportController {
    /** getReportOptions result: the report types and every hub, archived ones included (PC3). */
    public record ReportOptions(List<ReportType> types, List<Hub> hubs, LocalDate defaultFrom, LocalDate defaultTo) {}

    private final ReportBuilder builder;
    private final CsvExporter exporter;
    private final HubRepository hubs;
    private final Clock clock;

    public ReportController(ReportBuilder builder, CsvExporter exporter, HubRepository hubs, Clock clock) {
        this.builder = builder;
        this.exporter = exporter;
        this.hubs = hubs;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ReportOptions getReportOptions() {
        LocalDate today = LocalDate.now(clock);
        return new ReportOptions(List.of(ReportType.values()), hubs.findAllByOrderByName(), today.withDayOfMonth(1), today);
    }

    /** SSD 1 generateReport (PC1-PC4): validate the criteria, then build from read-only queries. */
    public Report generateReport(ReportCriteria c) {
        List<String> errors = c.validate(LocalDate.now(clock));
        if (!errors.isEmpty()) throw new BusinessRuleException(errors);
        return builder.build(c);
    }

    /** SSD 2 exportReport (PC5): converts the report on screen; no new query. */
    public byte[] exportReport(Report shown) {
        if (shown == null) throw new BusinessRuleException("Run a report before exporting it.");
        return exporter.toCsv(shown);
    }
}
