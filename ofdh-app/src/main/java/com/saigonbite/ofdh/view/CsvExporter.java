package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.domain.Report;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Boundary class that turns the shown Report into a CSV file (UC4 PC5). Author: 523H0009. */
@Component
public class CsvExporter {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public byte[] toCsv(Report r) {
        StringBuilder sb = new StringBuilder("﻿"); // BOM so that Excel opens UTF-8 correctly
        sb.append(cell(r.title())).append('\n');
        sb.append("Generated at,").append(TS.format(r.getGeneratedAt())).append('\n');
        sb.append("Period,").append(r.getCriteria().from()).append(" to ").append(r.getCriteria().to()).append('\n');
        sb.append(line(r.getColumns())).append('\n');
        for (List<Object> row : r.getRows()) {
            sb.append(line(row)).append('\n');
        }
        for (Map.Entry<String, Number> t : r.totals().entrySet()) {
            sb.append("Total ").append(cell(t.getKey())).append(',').append(t.getValue()).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String line(List<?> cells) {
        return cells.stream().map(c -> cell(String.valueOf(c))).collect(Collectors.joining(","));
    }

    private static String cell(String s) {
        return s.contains(",") || s.contains("\"") ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }
}
