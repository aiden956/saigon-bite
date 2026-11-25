package com.saigonbite.ofdh.domain;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;

/** Sales by hub (A-14): gross = money received, net = gross - completed refunds, outstanding COD apart. Author: 523H0009. */
public class SalesReport extends Report {
    private final long grossSales;
    private final long refunds;
    private final long netSales;
    private final long outstandingCod;

    public SalesReport(ReportCriteria c, LocalDateTime at, List<List<Object>> rows, long gross, long refunds, long outstanding) {
        super(c, at, List.of("Hub", "Online received (VND)", "Cash received (VND)", "Gross sales (VND)", "Refunds (VND)",
                "Net sales (VND)", "Outstanding COD (VND)"), rows, totals(gross, refunds, outstanding));
        this.grossSales = gross;
        this.refunds = refunds;
        this.netSales = gross - refunds;
        this.outstandingCod = outstanding;
    }

    private static LinkedHashMap<String, Number> totals(long gross, long refunds, long outstanding) {
        LinkedHashMap<String, Number> t = new LinkedHashMap<>();
        t.put("Gross sales (VND)", gross);
        t.put("Refunds (VND)", refunds);
        t.put("Net sales (VND)", gross - refunds);
        t.put("Outstanding COD (VND)", outstanding);
        return t;
    }

    @Override
    public String title() { return "Sales report"; }
    public long getGrossSales() { return grossSales; }
    public long getRefunds() { return refunds; }
    public long getNetSales() { return netSales; }
    public long getOutstandingCod() { return outstandingCod; }
}
