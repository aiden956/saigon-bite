package com.saigonbite.ofdh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.saigonbite.ofdh.controller.*;
import com.saigonbite.ofdh.controller.HubAdminDtos.HubDetail;
import com.saigonbite.ofdh.controller.PlaceOrderDtos.*;
import com.saigonbite.ofdh.domain.*;
import com.saigonbite.ofdh.view.CurrentUser;
import java.time.LocalDate;
import java.time.LocalTime;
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

/** Role checks (NFR2), every page renders, and one business scenario across UC3, UC1, S1, UC2 and UC4 (4.3.6). Author: 523H0009. */
@SpringBootTest
class WebAndIntegrationTests {
    @Autowired WebApplicationContext wac;
    @Autowired Fixtures fx;
    @Autowired HubAdminController hubs;
    @Autowired PlaceOrderController placeOrder;
    @Autowired KitchenController kitchen;
    @Autowired DeliveryController delivery;
    @Autowired ReportController reports;
    @Autowired JdbcTemplate jdbc;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    static MockHttpSession as(long id, String role, Long hubId) {
        MockHttpSession s = new MockHttpSession();
        s.setAttribute(CurrentUser.SESSION_KEY, new CurrentUser(id, "Test", role, hubId));
        return s;
    }

    @Test
    @DisplayName("NFR2: a page of another role is refused (403) and a page without sign-in redirects to the sign-in page")
    void roles() throws Exception {
        mvc.perform(get("/admin/hubs").session(as(9, "Customer", null))).andExpect(status().isForbidden());
        mvc.perform(get("/manager/reports").session(as(7, "Shipper", null))).andExpect(status().isForbidden());
        mvc.perform(post("/shipper/orders/1/claim").session(as(9, "Customer", null))).andExpect(status().isForbidden());
        mvc.perform(get("/customer/order")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Every main page renders for its role")
    void pagesRender() throws Exception {
        mvc.perform(get("/customer/order").param("addressId", "1").param("hubId", "1").session(as(9, "Customer", null))).andExpect(status().isOk());
        mvc.perform(get("/customer/orders").session(as(9, "Customer", null))).andExpect(status().isOk());
        mvc.perform(get("/kitchen").session(as(4, "Kitchen", 1L))).andExpect(status().isOk());
        mvc.perform(get("/shipper").session(as(7, "Shipper", null))).andExpect(status().isOk());
        mvc.perform(get("/admin/hubs").session(as(1, "Admin", null))).andExpect(status().isOk());
        mvc.perform(get("/admin/hubs/1").session(as(1, "Admin", null))).andExpect(status().isOk());
        mvc.perform(get("/admin/hubs/new").session(as(1, "Admin", null))).andExpect(status().isOk());
        mvc.perform(get("/manager/reports").session(as(2, "Manager", null))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("IT-01 integration: a hub created in UC3 takes a UC1 order that S1 cooks, UC2 delivers and UC4 reports")
    void scenario() {
        HubDetail hub = hubs.createHub(new HubForm("Integration Hub " + Fixtures.key().substring(0, 4), "District 4", "5 Khanh Hoi",
                3, LocalTime.of(0, 0), LocalTime.of(23, 59), List.of(1L)), Fixtures.ADMIN);
        long address = fx.address(Fixtures.LOCAL, hub.hubId(), "2.0");
        jdbc.update("INSERT INTO hub_menu_item (hub_id, item_id, is_available, updated_at) VALUES (?, 1, TRUE, LOCALTIMESTAMP)", hub.hubId());

        QuoteResult q = placeOrder.priceOrder(new OrderDraft(Fixtures.LOCAL, address, hub.hubId(), List.of(new LineRequest(1L, 2)), null));
        assertThat(q.ok()).isTrue();
        assertThat(q.quote().discountSource()).isEqualTo(DiscountSource.QuietHub); // 0 of 3 active orders: Quiet
        OrderConfirmation c = placeOrder.confirmOrder(new ConfirmOrderCommand(Fixtures.key(), Fixtures.LOCAL, address, hub.hubId(),
                List.of(new LineRequest(1L, 2)), null, PaymentMethod.Cash, null, q.quote().total()));
        assertThat(c.outcome()).isEqualTo(Outcome.Placed);
        assertThat(kitchen.queue(hub.hubId())).extracting(KitchenController.QueueRow::orderId).containsExactly(c.orderId()); // PC6

        kitchen.accept(c.orderId(), hub.hubId());
        kitchen.startPreparing(c.orderId(), hub.hubId());
        kitchen.markReady(c.orderId(), hub.hubId());
        assertThat(delivery.listReadyOrders(Fixtures.SHIPPER_A)).extracting(DeliveryDtos.ReadyOrderRow::orderId).contains(c.orderId());
        var d = delivery.claimOrder(c.orderId(), Fixtures.SHIPPER_A);
        delivery.confirmPickup(d.deliveryId(), Fixtures.SHIPPER_A);
        delivery.confirmDelivery(d.deliveryId(), Fixtures.SHIPPER_A, q.quote().total());

        LocalDate today = LocalDate.now();
        SalesReport sales = (SalesReport) reports.generateReport(new ReportCriteria(ReportType.Sales, List.of(hub.hubId()), today, today));
        assertThat(sales.getGrossSales()).isEqualTo(q.quote().total());
        DeliveryPerformanceReport perf = (DeliveryPerformanceReport) reports.generateReport(
                new ReportCriteria(ReportType.DeliveryPerformance, List.of(hub.hubId()), today, today));
        assertThat(perf.totals().get("Deliveries finished")).isEqualTo(1L);
    }
}
