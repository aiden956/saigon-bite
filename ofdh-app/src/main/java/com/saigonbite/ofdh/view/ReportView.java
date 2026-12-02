package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.ReportController;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import com.saigonbite.ofdh.domain.Report;
import com.saigonbite.ofdh.domain.ReportCriteria;
import com.saigonbite.ofdh.domain.ReportType;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/**
 * Boundary for UC4. The view keeps the Report it is showing in the session (getShownReport), so the export never runs a new
 * query and the file equals the screen (PC5). Author: 523H0009 (Le Duy Hai Dang).
 */
@Controller
@RequestMapping("/manager/reports")
public class ReportView {
    static final String SHOWN = "shownReport";
    private final ReportController controller;

    public ReportView(ReportController controller) {
        this.controller = controller;
    }

    @GetMapping
    public String options(Model model, HttpSession session) {
        var o = controller.getReportOptions(); // showOptions
        model.addAttribute("options", o);
        Report shown = (Report) session.getAttribute(SHOWN);
        if (shown != null) {
            model.addAttribute("report", shown);
            model.addAttribute("chart", ReportChart.of(shown));
            fillCriteria(model, shown.getCriteria());
        } else {
            fillCriteria(model, new ReportCriteria(ReportType.Sales, o.hubs().stream().map(h -> h.getHubId()).toList(),
                    o.defaultFrom(), o.defaultTo()));
        }
        return "reports";
    }

    @PostMapping
    public String run(@RequestParam ReportType type, @RequestParam(required = false) List<Long> hubIds,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, Model model, HttpSession session) {
        ReportCriteria c = new ReportCriteria(type, hubIds, from, to);
        model.addAttribute("options", controller.getReportOptions());
        fillCriteria(model, c);
        session.removeAttribute(SHOWN);
        try {
            Report r = controller.generateReport(c);
            if (r.isEmpty()) {
                model.addAttribute("empty", "No data for this period."); // showEmpty
            } else {
                session.setAttribute(SHOWN, r);
                model.addAttribute("report", r); // showReport
                model.addAttribute("chart", ReportChart.of(r));
            }
        } catch (BusinessRuleException e) {
            model.addAttribute("errors", e.getReasons()); // showError
        }
        return "reports";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(HttpSession session) {
        Report shown = (Report) session.getAttribute(SHOWN);
        byte[] csv = controller.exportReport(shown);
        String name = shown.getCriteria().type() + "_" + shown.getCriteria().from() + "_" + shown.getCriteria().to() + "_"
                + shown.getGeneratedAt().format(DateTimeFormatter.ofPattern("HHmmss")) + ".csv";
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8")).body(csv);
    }

    private void fillCriteria(Model model, ReportCriteria c) {
        model.addAttribute("type", c.type());
        model.addAttribute("hubIds", c.hubIds());
        model.addAttribute("from", c.from());
        model.addAttribute("to", c.to());
    }
}
