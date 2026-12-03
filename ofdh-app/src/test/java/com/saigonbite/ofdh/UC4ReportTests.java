package com.saigonbite.ofdh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import com.saigonbite.ofdh.Fixtures.Scenario;
import com.saigonbite.ofdh.controller.ReportController;
import com.saigonbite.ofdh.domain.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Test cases T-14 to T-16, derived from the UC4 post-conditions (section 2.2.4). Author: 523H0009. */
@SpringBootTest
class UC4ReportTests {
    static final LocalDate FROM = LocalDate.of(2026, 10, 10), TO = LocalDate.of(2026, 10, 12);
    @Autowired Fixtures fx;
    @Autowired ReportController controller;
    @Autowired JdbcTemplate jdbc;
    @Autowired WebApplicationContext wac;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(springSecurity()).build();
    }

    /** One order with its payment, placed on 11 Oct 2026 at the given hour. Returns the order id. */
    private long order(long hubId, long address, String payType, String status, long amount, String extraCols, String extraVals) {
        long id = fx.insertKey("INSERT INTO orders (idempotency_key, customer_id, hub_id, address_id, state, placed_at, distance_km, "
                + "delivery_address_snapshot, food_subtotal, delivery_fee, discount_amount, discount_source, total_due) VALUES "
                + "(?, 9, ?, ?, ?, TIMESTAMP '2026-10-11 12:00:00', 1.0, 'x', ?, 15000, 0, 'None', ?)",
                "t14-" + Fixtures.key(), hubId, address, status.equals("Due") ? "Ready" : "Delivered", amount - 15000, amount);
        jdbc.update("INSERT INTO payment (order_id, payment_type, amount, status, created_at" + extraCols + ") VALUES (?, ?, ?, ?, "
                + "TIMESTAMP '2026-10-11 12:00:00'" + extraVals + ")", id, payType, amount, status);
        return id;
    }

    /** The T-14 ledger for a new hub, so that no other data falls into the period. */
    private long seedLedger() {
        Scenario s = fx.hub(10);
        long a = fx.address(Fixtures.LOCAL, s.hubId(), "1.0");
        String cash = ", collected_amount, collected_at";
        String collected = ", 100000, TIMESTAMP '2026-10-11 12:40:00'";
        for (int i = 0; i < 3; i++) order(s.hubId(), a, "CASH", "Collected", 100_000, cash, collected);
        String online = ", method, provider_reference, captured_at";
        order(s.hubId(), a, "ONLINE", "Paid", 100_000, online, ", 'Wallet', 'MOCK-A', TIMESTAMP '2026-10-11 12:00:00'");
        long refunded = order(s.hubId(), a, "ONLINE", "Refunded", 50_000, online, ", 'Card', 'MOCK-B', TIMESTAMP '2026-10-11 12:00:00'");
        jdbc.update("INSERT INTO refund (order_id, amount, status, requested_at, completed_at) VALUES (?, 50000, 'Completed', "
                + "TIMESTAMP '2026-10-11 15:00:00', TIMESTAMP '2026-10-12 09:00:00')", refunded);
        order(s.hubId(), a, "CASH", "Due", 80_000, "", "");
        return s.hubId();
    }

    @Test
    @DisplayName("T-14 PC2: gross 450,000, refunds 50,000, net 400,000, outstanding COD 80,000; totals equal the rows")
    void t14() {
        long hubId = seedLedger();
        SalesReport r = (SalesReport) controller.generateReport(new ReportCriteria(ReportType.Sales, List.of(hubId), FROM, TO));
        assertThat(r.getGrossSales()).isEqualTo(450_000);
        assertThat(r.getRefunds()).isEqualTo(50_000);
        assertThat(r.getNetSales()).isEqualTo(400_000);
        assertThat(r.getOutstandingCod()).isEqualTo(80_000);
        assertThat(r.getRows()).singleElement().satisfies(row -> {
            assertThat(row.get(3)).isEqualTo(450_000L); // gross
            assertThat(row.get(5)).isEqualTo(400_000L); // net
            assertThat(row.get(6)).isEqualTo(80_000L);  // outstanding
        });
    }

    @Test
    @DisplayName("T-15 PC1: a period with no orders shows \"No data for this period\" and no zero totals")
    void t15() throws Exception {
        Report r = controller.generateReport(new ReportCriteria(ReportType.Sales, List.of(1L), LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30)));
        assertThat(r.isEmpty()).isTrue();
        String html = mvc.perform(post("/manager/reports").with(manager()).with(csrf()).param("type", "Sales").param("hubIds", "1")
                .param("from", "2026-09-01").param("to", "2026-09-30")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains("No data for this period.").doesNotContain("Gross sales (VND)");
    }

    @Test
    @DisplayName("T-16 PC5: the CSV equals the report on screen; a payment added after showing it is not in the file")
    void t16() throws Exception {
        long hubId = seedLedger();
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/manager/reports").session(session).with(manager()).with(csrf()).param("type", "Sales").param("hubIds", String.valueOf(hubId))
                .param("from", FROM.toString()).param("to", TO.toString())).andExpect(status().isOk());
        SalesReport shown = (SalesReport) session.getAttribute("shownReport");
        assertThat(shown.getGrossSales()).isEqualTo(450_000);

        long a = jdbc.queryForObject("SELECT MIN(address_id) FROM orders WHERE hub_id = ?", Long.class, hubId);
        order(hubId, a, "CASH", "Collected", 70_000, ", collected_amount, collected_at", ", 70000, TIMESTAMP '2026-10-11 13:00:00'");

        String csv = mvc.perform(get("/manager/reports/export").session(session).with(manager())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains("Generated at," + shown.getGeneratedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        assertThat(csv).contains("Total Gross sales (VND),450000").contains("Total Net sales (VND),400000")
                .doesNotContain("520000");
        assertThat(csv.lines().filter(l -> l.startsWith("Test Hub"))).hasSize(1);
        // a new run does see the new payment, so the CSV really came from the shown report
        SalesReport fresh = (SalesReport) controller.generateReport(new ReportCriteria(ReportType.Sales, List.of(hubId), FROM, TO));
        assertThat(fresh.getGrossSales()).isEqualTo(520_000);
    }

    @Test
    @DisplayName("UC4 exception 1, A-17: a period longer than 92 days or ending in the future is refused")
    void criteria() {
        LocalDate today = LocalDate.now();
        assertThat(new ReportCriteria(ReportType.Sales, List.of(1L), today.minusDays(92), today).validate(today))
                .contains("The period can be at most 92 days.");
        assertThat(new ReportCriteria(ReportType.Sales, List.of(1L), today.minusDays(91), today).validate(today)).isEmpty();
        assertThat(new ReportCriteria(ReportType.Sales, List.of(1L), today, today.plusDays(1)).validate(today))
                .contains("The period cannot end in the future.");
    }

    @Test
    @DisplayName("UC4 PC2, PC3: workload and delivery reports include the archived Thu Duc Hub and their totals match the rows")
    void otherReports() {
        ReportCriteria c = new ReportCriteria(ReportType.DeliveryPerformance, List.of(1L, 2L, 3L, 4L), LocalDate.of(2026, 11, 2),
                LocalDate.of(2026, 11, 28));
        DeliveryPerformanceReport d = (DeliveryPerformanceReport) controller.generateReport(c);
        assertThat(d.getRows()).extracting(r -> r.get(0)).contains("Thu Duc Hub");
        long finished = d.getRows().stream().mapToLong(r -> (Long) r.get(1)).sum();
        assertThat(d.totals().get("Deliveries finished")).isEqualTo(finished);
        HubWorkloadReport w = (HubWorkloadReport) controller.generateReport(new ReportCriteria(ReportType.HubWorkload,
                c.hubIds(), c.from(), c.to()));
        long accepted = w.getRows().stream().mapToLong(r -> ((Number) r.get(2)).longValue()).sum();
        assertThat(w.totals().get("Orders accepted")).isEqualTo(accepted);
        assertThat(w.getRows()).extracting(r -> r.get(0)).contains("Thu Duc Hub");
    }

    static org.springframework.test.web.servlet.request.RequestPostProcessor manager() {
        return TestAuth.as(2L, "Manager", null);
    }
}
