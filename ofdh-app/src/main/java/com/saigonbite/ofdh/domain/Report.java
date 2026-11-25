package com.saigonbite.ofdh.domain;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A report computed on demand and never stored (UC4 PC4). The view keeps the shown instance in the session so that the
 * CSV export is made from exactly these rows, totals and generation time (PC5). Author: 523H0009.
 */
public abstract class Report implements java.io.Serializable {
    private final ReportCriteria criteria;
    private final LocalDateTime generatedAt;
    private final List<String> columns;
    private final List<List<Object>> rows;
    private final LinkedHashMap<String, Number> totals;

    protected Report(ReportCriteria criteria, LocalDateTime generatedAt, List<String> columns, List<List<Object>> rows,
                     LinkedHashMap<String, Number> totals) {
        this.criteria = criteria;
        this.generatedAt = generatedAt;
        this.columns = List.copyOf(columns);
        this.rows = rows.stream().map(r -> Collections.unmodifiableList(new java.util.ArrayList<>(r))).toList();
        this.totals = totals;
    }

    public abstract String title();

    /** PC1: no records in the period gives "No data for this period", never zero totals. */
    public boolean isEmpty() {
        return rows.isEmpty();
    }

    public Map<String, Number> totals() {
        return Collections.unmodifiableMap(totals);
    }

    public ReportCriteria getCriteria() { return criteria; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public List<String> getColumns() { return columns; }
    public List<List<Object>> getRows() { return rows; }
}
