package com.saigonbite.ofdh.domain;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;

/** Hub workload: accepted orders, peak hour, peak load against capacity and minutes at capacity. Author: 523H0009. */
public class HubWorkloadReport extends Report {
    private final int peakLoadPercent;
    private final long busyMinutes;

    public HubWorkloadReport(ReportCriteria c, LocalDateTime at, List<List<Object>> rows, long accepted, int peakLoadPercent,
                             long busyMinutes) {
        super(c, at, List.of("Hub", "Capacity", "Orders accepted", "Peak hour", "Orders in peak hour", "Peak active orders",
                "Peak load (%)", "Busy minutes"), rows, totals(accepted, peakLoadPercent, busyMinutes));
        this.peakLoadPercent = peakLoadPercent;
        this.busyMinutes = busyMinutes;
    }

    private static LinkedHashMap<String, Number> totals(long accepted, int peak, long busy) {
        LinkedHashMap<String, Number> t = new LinkedHashMap<>();
        t.put("Orders accepted", accepted);
        t.put("Highest peak load (%)", peak);
        t.put("Busy minutes", busy);
        return t;
    }

    @Override
    public String title() { return "Hub workload report"; }
    public int getPeakLoadPercent() { return peakLoadPercent; }
    public long getBusyMinutes() { return busyMinutes; }
}
