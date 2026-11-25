package com.saigonbite.ofdh.domain;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;

/** Delivery performance: delivery time from pickup to outcome (A-14), 90th percentile and failure rate. Author: 523H0009. */
public class DeliveryPerformanceReport extends Report {
    private final double avgMinutes;
    private final double p90Minutes;
    private final double failureRate;

    public DeliveryPerformanceReport(ReportCriteria c, LocalDateTime at, List<List<Object>> rows, long finished, double avg,
                                     double p90, double failureRate) {
        super(c, at, List.of("Hub", "Deliveries finished", "Delivered", "Failed", "Average minutes", "90th percentile minutes",
                "Failure rate (%)"), rows, totals(finished, avg, p90, failureRate));
        this.avgMinutes = avg;
        this.p90Minutes = p90;
        this.failureRate = failureRate;
    }

    private static LinkedHashMap<String, Number> totals(long finished, double avg, double p90, double rate) {
        LinkedHashMap<String, Number> t = new LinkedHashMap<>();
        t.put("Deliveries finished", finished);
        t.put("Average minutes", avg);
        t.put("90th percentile minutes", p90);
        t.put("Failure rate (%)", rate);
        return t;
    }

    @Override
    public String title() { return "Delivery performance report"; }
    public double getAvgMinutes() { return avgMinutes; }
    public double getP90Minutes() { return p90Minutes; }
    public double getFailureRate() { return failureRate; }
}
