package com.saigonbite.ofdh.dataaccess;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** SQL for the UC4 reports. Plain SELECT statements only, so no persistent data changes (PC4). Author: 523H0009. */
@Repository
public class JdbcReportQueryDao implements ReportQueryDao {
    private final NamedParameterJdbcTemplate jdbc;

    public JdbcReportQueryDao(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static MapSqlParameterSource params(List<Long> hubIds, LocalDate from, LocalDate to) {
        return new MapSqlParameterSource()
                .addValue("hubIds", hubIds)
                .addValue("start", from.atStartOfDay())
                .addValue("end", to.plusDays(1).atStartOfDay()); // half-open interval [start, end)
    }

    /** Gross sales: every online capture and every cash collection in the period, whatever the payment's later status. */
    @Override
    public List<HubMoney> sumReceivedPayments(List<Long> hubIds, LocalDate from, LocalDate to) {
        String sql = """
                SELECT h.hub_id, h.name,
                       COALESCE(SUM(CASE WHEN p.payment_type = 'ONLINE' AND p.captured_at >= :start AND p.captured_at < :end
                                         THEN p.amount END), 0) AS online_received,
                       COALESCE(SUM(CASE WHEN p.payment_type = 'CASH' AND p.collected_at >= :start AND p.collected_at < :end
                                         THEN p.collected_amount END), 0) AS cash_received
                FROM hub h
                JOIN orders o ON o.hub_id = h.hub_id
                JOIN payment p ON p.order_id = o.order_id
                WHERE h.hub_id IN (:hubIds)
                  AND ((p.captured_at >= :start AND p.captured_at < :end) OR (p.collected_at >= :start AND p.collected_at < :end))
                GROUP BY h.hub_id, h.name
                ORDER BY h.name
                """;
        return jdbc.query(sql, params(hubIds, from, to), (rs, i) -> new HubMoney(rs.getLong(1), rs.getString(2), rs.getLong(3),
                rs.getLong(4)));
    }

    /** Refunds completed in the period. */
    @Override
    public List<HubAmount> sumCompletedRefunds(List<Long> hubIds, LocalDate from, LocalDate to) {
        String sql = """
                SELECT h.hub_id, h.name, SUM(r.amount)
                FROM refund r
                JOIN orders o ON o.order_id = r.order_id
                JOIN hub h ON h.hub_id = o.hub_id
                WHERE h.hub_id IN (:hubIds) AND r.status = 'Completed'
                  AND r.completed_at >= :start AND r.completed_at < :end
                GROUP BY h.hub_id, h.name
                """;
        return jdbc.query(sql, params(hubIds, from, to), (rs, i) -> new HubAmount(rs.getLong(1), rs.getString(2), rs.getLong(3)));
    }

    /** Outstanding COD: cash still Due for orders placed in the period, plus any shortfall recorded in the period. */
    @Override
    public List<HubAmount> sumOutstandingCod(List<Long> hubIds, LocalDate from, LocalDate to) {
        String sql = """
                SELECT h.hub_id, h.name,
                       SUM(CASE WHEN p.status = 'Due' THEN p.amount ELSE p.amount - p.collected_amount END)
                FROM payment p
                JOIN orders o ON o.order_id = p.order_id
                JOIN hub h ON h.hub_id = o.hub_id
                WHERE h.hub_id IN (:hubIds) AND p.payment_type = 'CASH'
                  AND ((p.status = 'Due' AND o.placed_at >= :start AND o.placed_at < :end)
                    OR (p.status = 'Discrepancy' AND p.collected_amount < p.amount
                        AND p.collected_at >= :start AND p.collected_at < :end))
                GROUP BY h.hub_id, h.name
                """;
        return jdbc.query(sql, params(hubIds, from, to), (rs, i) -> new HubAmount(rs.getLong(1), rs.getString(2), rs.getLong(3)));
    }

    @Override
    public List<HourCount> countAcceptedByHourAndHub(List<Long> hubIds, LocalDate from, LocalDate to) {
        String sql = """
                SELECT h.hub_id, h.name, EXTRACT(HOUR FROM o.accepted_at) AS hr, COUNT(*)
                FROM orders o
                JOIN hub h ON h.hub_id = o.hub_id
                WHERE h.hub_id IN (:hubIds) AND o.accepted_at >= :start AND o.accepted_at < :end
                GROUP BY h.hub_id, h.name, EXTRACT(HOUR FROM o.accepted_at)
                ORDER BY h.name, hr
                """;
        return jdbc.query(sql, params(hubIds, from, to), (rs, i) -> new HourCount(rs.getLong(1), rs.getString(2), rs.getInt(3),
                rs.getLong(4)));
    }

    /** Each accepted order occupies a capacity slot from acceptedAt until readyAt (A-03); open intervals end now. */
    @Override
    public List<ActiveInterval> activeIntervals(List<Long> hubIds, LocalDate from, LocalDate to) {
        String sql = """
                SELECT h.hub_id, h.name, h.max_active_orders, o.accepted_at, COALESCE(o.ready_at, o.closed_at)
                FROM orders o
                JOIN hub h ON h.hub_id = o.hub_id
                WHERE h.hub_id IN (:hubIds) AND o.accepted_at >= :start AND o.accepted_at < :end
                ORDER BY h.hub_id, o.accepted_at
                """;
        return jdbc.query(sql, params(hubIds, from, to), (rs, i) -> new ActiveInterval(rs.getLong(1), rs.getString(2),
                rs.getInt(3), rs.getObject(4, java.time.LocalDateTime.class), rs.getObject(5, java.time.LocalDateTime.class)));
    }

    /** Finished deliveries whose outcome falls in the period; delivery time runs from pickup to outcome (A-14). */
    @Override
    public List<DeliveryDuration> deliveryDurations(List<Long> hubIds, LocalDate from, LocalDate to) {
        String sql = """
                SELECT h.hub_id, h.name, d.state, d.picked_up_at, d.outcome_at
                FROM delivery d
                JOIN orders o ON o.order_id = d.order_id
                JOIN hub h ON h.hub_id = o.hub_id
                WHERE h.hub_id IN (:hubIds) AND d.state IN ('Delivered', 'Failed')
                  AND d.outcome_at >= :start AND d.outcome_at < :end
                ORDER BY h.name
                """;
        return jdbc.query(sql, params(hubIds, from, to), (rs, i) -> new DeliveryDuration(rs.getLong(1), rs.getString(2),
                rs.getString(3), rs.getObject(4, java.time.LocalDateTime.class), rs.getObject(5, java.time.LocalDateTime.class)));
    }
}
