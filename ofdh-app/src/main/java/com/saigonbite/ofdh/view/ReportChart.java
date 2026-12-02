package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.domain.DeliveryPerformanceReport;
import com.saigonbite.ofdh.domain.HubWorkloadReport;
import com.saigonbite.ofdh.domain.Report;
import com.saigonbite.ofdh.domain.SalesReport;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Bar chart drawn by the reports page from the report on screen (no new query, same rows as the table and the CSV).
 * Each hub gets one row with one or more bars; a bar is made of coloured segments sized in percent of the chart scale.
 * Author: 523H0009 (Le Duy Hai Dang).
 */
public record ReportChart(String caption, List<Legend> legend, List<Row> rows) {
    public record Legend(String label, String tone) {}
    public record Segment(double pct, String tone) {}
    public record Bar(List<Segment> segments, String text) {}
    public record Row(String label, List<Bar> bars) {}

    private static final NumberFormat VND = NumberFormat.getIntegerInstance(Locale.US);

    public static ReportChart of(Report report) {
        if (report == null || report.isEmpty()) return null;
        if (report instanceof SalesReport) return sales(report);
        if (report instanceof HubWorkloadReport) return workload(report);
        if (report instanceof DeliveryPerformanceReport) return delivery(report);
        return null;
    }

    /** Columns: Hub, Online, Cash, Gross, Refunds, Net, Outstanding COD. One stacked bar: online + cash = gross. */
    private static ReportChart sales(Report r) {
        double max = r.getRows().stream().mapToDouble(x -> num(x, 3)).max().orElse(0);
        List<Row> rows = new ArrayList<>();
        for (List<Object> x : r.getRows()) {
            rows.add(new Row(String.valueOf(x.get(0)), List.of(new Bar(List.of(new Segment(pct(num(x, 1), max), "c1"),
                    new Segment(pct(num(x, 2), max), "c2")), VND.format((long) num(x, 3)) + " VND"))));
        }
        return new ReportChart("Gross sales by hub", List.of(new Legend("Online received", "c1"), new Legend("Cash received", "c2")), rows);
    }

    /** Columns: Hub, Capacity, Accepted, Peak hour, Orders in peak hour, Peak active, Peak load %, Busy minutes. */
    private static ReportChart workload(Report r) {
        double maxOrders = r.getRows().stream().mapToDouble(x -> num(x, 2)).max().orElse(0);
        List<Row> rows = new ArrayList<>();
        for (List<Object> x : r.getRows()) {
            rows.add(new Row(String.valueOf(x.get(0)), List.of(
                    new Bar(List.of(new Segment(pct(num(x, 2), maxOrders), "c1")), (long) num(x, 2) + " orders accepted"),
                    new Bar(List.of(new Segment(Math.min(100, num(x, 6)), num(x, 6) >= 100 ? "c3" : "c2")),
                            (long) num(x, 6) + " % peak load"))));
        }
        return new ReportChart("Orders accepted and peak load by hub",
                List.of(new Legend("Orders accepted", "c1"), new Legend("Peak load, % of capacity", "c2"), new Legend("Reached capacity", "c3")), rows);
    }

    /** Columns: Hub, Finished, Delivered, Failed, Average minutes, 90th percentile minutes, Failure rate %. */
    private static ReportChart delivery(Report r) {
        double max = r.getRows().stream().mapToDouble(x -> Math.max(num(x, 4), num(x, 5))).max().orElse(0);
        List<Row> rows = new ArrayList<>();
        for (List<Object> x : r.getRows()) {
            rows.add(new Row(String.valueOf(x.get(0)), List.of(
                    new Bar(List.of(new Segment(pct(num(x, 4), max), "c1")), num(x, 4) + " min average"),
                    new Bar(List.of(new Segment(pct(num(x, 5), max), "c4")), "9 in 10 within " + num(x, 5) + " min"))));
        }
        return new ReportChart("Delivery time by hub, pickup to hand-over",
                List.of(new Legend("Average", "c1"), new Legend("90th percentile", "c4")), rows);
    }

    private static double num(List<Object> row, int i) {
        return row.get(i) instanceof Number n ? n.doubleValue() : 0;
    }

    private static double pct(double v, double max) {
        return max <= 0 ? 0 : Math.round(v * 1000 / max) / 10.0;
    }
}
