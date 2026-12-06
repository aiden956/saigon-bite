package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.dataaccess.OrderRepository;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import com.saigonbite.ofdh.domain.Order;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Support flow S4 (FR24, A-10): scheduled nightly archiving of closed orders older than the configured retention period
 * (90 days by default), plus on-demand admin inspection and execution. Archived orders stay in the database and remain
 * included in UC4 historical reports. Author: 523H0009.
 */
@Service
public class ArchiveController {
    private static final Logger log = LoggerFactory.getLogger(ArchiveController.class);

    private final OrderRepository orders;
    private final Clock clock;
    private final int defaultRetentionDays;

    public ArchiveController(OrderRepository orders, Clock clock,
                             @Value("${ofdh.archive.retention-days:90}") int defaultRetentionDays) {
        this.orders = orders;
        this.clock = clock;
        this.defaultRetentionDays = defaultRetentionDays;
    }

    public record ArchivedRow(Long orderId, String hubName, String customerName, String state,
                              long totalDue, LocalDateTime closedAt, LocalDateTime archivedAt) {}

    public record ArchiveSummary(int retentionDays, int eligibleCount, long archivedCount, List<ArchivedRow> recentArchived) {}

    public int retentionDays() {
        return defaultRetentionDays;
    }

    @Scheduled(cron = "0 0 2 * * *", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public void runScheduledArchive() {
        int count = archiveOlderThan(defaultRetentionDays);
        if (count > 0) {
            log.info("S4 scheduled archive: archived {} closed orders older than {} days", count, defaultRetentionDays);
        }
    }

    @Transactional
    public int archiveOlderThan(int days) {
        if (days < 1) {
            throw new BusinessRuleException("Retention window must be at least 1 day.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime cutoff = now.minusDays(days);
        List<Order> eligible = orders.findEligibleForArchive(cutoff);
        for (Order o : eligible) {
            o.archive(now);
        }
        orders.saveAll(eligible);
        return eligible.size();
    }

    @Transactional(readOnly = true)
    public ArchiveSummary summary() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minusDays(defaultRetentionDays);
        int eligible = orders.findEligibleForArchive(cutoff).size();
        long archived = orders.countByArchivedAtIsNotNull();
        List<ArchivedRow> recent = orders.findArchivedOrders().stream().limit(30)
                .map(o -> new ArchivedRow(o.getOrderId(), o.getHub().getName(), o.getCustomer().getFullName(),
                        o.getState().name(), o.getTotalDue(), o.getClosedAt(), o.getArchivedAt()))
                .toList();
        return new ArchiveSummary(defaultRetentionDays, eligible, archived, recent);
    }
}
