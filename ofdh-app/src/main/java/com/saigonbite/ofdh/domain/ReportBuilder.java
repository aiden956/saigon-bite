package com.saigonbite.ofdh.domain;

import com.saigonbite.ofdh.dataaccess.ReportQueryDao;
import com.saigonbite.ofdh.dataaccess.ReportQueryDao.ActiveInterval;
import com.saigonbite.ofdh.dataaccess.ReportQueryDao.DeliveryDuration;
import com.saigonbite.ofdh.dataaccess.ReportQueryDao.HourCount;
import com.saigonbite.ofdh.dataaccess.ReportQueryDao.HubAmount;
import com.saigonbite.ofdh.dataaccess.ReportQueryDao.HubMoney;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Domain service that builds a report from read-only queries (UC4). Totals are always the sum of the rows (PC2).
 * Author: 523H0009.
 */
@Service
public class ReportBuilder {
    private final ReportQueryDao dao;
    private final Clock clock;

    public ReportBuilder(ReportQueryDao dao, Clock clock) {
        this.dao = dao;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Report build(ReportCriteria c) {
        return switch (c.type()) {
            case Sales -> buildSales(c);
            case HubWorkload -> buildWorkload(c);
            case DeliveryPerformance -> buildDelivery(c);
        };
    }

    private SalesReport buildSales(ReportCriteria c) {
        Map<Long, String> names = new TreeMap<>();
        Map<Long, long[]> money = new HashMap<>(); // online, cash, refunds, outstanding
        for (HubMoney m : dao.sumReceivedPayments(c.hubIds(), c.from(), c.to())) {
            names.put(m.hubId(), m.hubName());
            long[] v = money.computeIfAbsent(m.hubId(), k -> new long[4]);
            v[0] += m.onlineReceived();
            v[1] += m.cashReceived();
        }
        for (HubAmount r : dao.sumCompletedRefunds(c.hubIds(), c.from(), c.to())) {
            names.put(r.hubId(), r.hubName());
            money.computeIfAbsent(r.hubId(), k -> new long[4])[2] += r.amount();
        }
        for (HubAmount o : dao.sumOutstandingCod(c.hubIds(), c.from(), c.to())) {
            names.put(o.hubId(), o.hubName());
            money.computeIfAbsent(o.hubId(), k -> new long[4])[3] += o.amount();
        }
        List<List<Object>> rows = new ArrayList<>();
        long gross = 0, refunds = 0, outstanding = 0;
        for (Long hubId : sortedByName(names)) {
            long[] v = money.get(hubId);
            long g = v[0] + v[1];
            rows.add(List.of(names.get(hubId), v[0], v[1], g, v[2], g - v[2], v[3]));
            gross += g;
            refunds += v[2];
            outstanding += v[3];
        }
        return new SalesReport(c, now(), rows, gross, refunds, outstanding);
    }

    private HubWorkloadReport buildWorkload(ReportCriteria c) {
        Map<Long, List<HourCount>> hours = dao.countAcceptedByHourAndHub(c.hubIds(), c.from(), c.to()).stream()
                .collect(Collectors.groupingBy(HourCount::hubId));
        Map<Long, List<ActiveInterval>> intervals = dao.activeIntervals(c.hubIds(), c.from(), c.to()).stream()
                .collect(Collectors.groupingBy(ActiveInterval::hubId));
        Map<Long, String> names = new TreeMap<>();
        intervals.forEach((id, list) -> names.put(id, list.get(0).hubName()));
        LocalDateTime cutoff = min(now(), c.to().plusDays(1).atStartOfDay());
        List<List<Object>> rows = new ArrayList<>();
        long accepted = 0, busy = 0;
        int peakPercent = 0;
        for (Long hubId : sortedByName(names)) {
            List<ActiveInterval> list = intervals.get(hubId);
            int capacity = list.get(0).capacity();
            HourCount peakHour = hours.getOrDefault(hubId, List.of()).stream()
                    .max(Comparator.comparingLong(HourCount::accepted).thenComparing(h -> -h.hour())).orElse(null);
            // sweep line over slot start (+1) and end (-1) events
            TreeMap<LocalDateTime, Integer> events = new TreeMap<>();
            for (ActiveInterval i : list) {
                LocalDateTime end = i.readyAt() == null ? cutoff : min(i.readyAt(), cutoff);
                if (!end.isAfter(i.acceptedAt())) continue;
                events.merge(i.acceptedAt(), 1, Integer::sum);
                events.merge(end, -1, Integer::sum);
            }
            int active = 0, peak = 0;
            long busyMinutes = 0;
            LocalDateTime prev = null;
            for (Map.Entry<LocalDateTime, Integer> e : events.entrySet()) {
                if (prev != null && active >= capacity) busyMinutes += Duration.between(prev, e.getKey()).toMinutes();
                active += e.getValue();
                peak = Math.max(peak, active);
                prev = e.getKey();
            }
            int percent = (int) Math.round(100.0 * peak / capacity);
            rows.add(List.of(names.get(hubId), capacity, list.size(),
                    peakHour == null ? "-" : String.format("%02d:00-%02d:59", peakHour.hour(), peakHour.hour()),
                    peakHour == null ? 0L : peakHour.accepted(), peak, percent, busyMinutes));
            accepted += list.size();
            busy += busyMinutes;
            peakPercent = Math.max(peakPercent, percent);
        }
        return new HubWorkloadReport(c, now(), rows, accepted, peakPercent, busy);
    }

    private DeliveryPerformanceReport buildDelivery(ReportCriteria c) {
        Map<Long, List<DeliveryDuration>> byHub = dao.deliveryDurations(c.hubIds(), c.from(), c.to()).stream()
                .collect(Collectors.groupingBy(DeliveryDuration::hubId));
        Map<Long, String> names = new TreeMap<>();
        byHub.forEach((id, list) -> names.put(id, list.get(0).hubName()));
        List<List<Object>> rows = new ArrayList<>();
        List<Long> all = new ArrayList<>();
        long finished = 0, failed = 0;
        for (Long hubId : sortedByName(names)) {
            List<DeliveryDuration> list = byHub.get(hubId);
            List<Long> minutes = list.stream().map(d -> Duration.between(d.pickedUpAt(), d.outcomeAt()).toMinutes()).sorted().toList();
            long f = list.stream().filter(d -> "Failed".equals(d.state())).count();
            rows.add(List.of(names.get(hubId), (long) list.size(), list.size() - f, f, round1(avg(minutes)), round1(p90(minutes)),
                    round1(100.0 * f / list.size())));
            all.addAll(minutes);
            finished += list.size();
            failed += f;
        }
        Collections.sort(all);
        double rate = finished == 0 ? 0 : round1(100.0 * failed / finished);
        return new DeliveryPerformanceReport(c, now(), rows, finished, round1(avg(all)), round1(p90(all)), rate);
    }

    private static List<Long> sortedByName(Map<Long, String> names) {
        return names.keySet().stream().sorted(Comparator.comparing(names::get)).toList();
    }

    private static double avg(List<Long> v) {
        return v.isEmpty() ? 0 : v.stream().mapToLong(Long::longValue).average().orElse(0);
    }

    /** Nearest-rank 90th percentile of a sorted list. */
    private static double p90(List<Long> sorted) {
        if (sorted.isEmpty()) return 0;
        int rank = (int) Math.ceil(0.9 * sorted.size());
        return sorted.get(Math.max(rank, 1) - 1);
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static LocalDateTime min(LocalDateTime a, LocalDateTime b) {
        return a.isBefore(b) ? a : b;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
