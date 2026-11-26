package com.saigonbite.ofdh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.saigonbite.ofdh.Fixtures.Scenario;
import com.saigonbite.ofdh.controller.*;
import com.saigonbite.ofdh.controller.HubAdminDtos.HubDetail;
import com.saigonbite.ofdh.controller.PlaceOrderDtos.HubOption;
import com.saigonbite.ofdh.controller.PlaceOrderDtos.OrderConfirmation;
import com.saigonbite.ofdh.domain.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** Test cases T-11 to T-13, derived from the UC3 post-conditions (section 2.2.3). Author: 523H0009. */
@SpringBootTest
class UC3ManageHubsTests {
    @Autowired Fixtures fx;
    @Autowired HubAdminController controller;
    @Autowired PlaceOrderController placeOrder;
    @Autowired KitchenController kitchen;
    @Autowired DeliveryController delivery;
    @Autowired ReportController reports;
    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("T-11 PC1: create \"Q7 Hub\" with capacity 12, 10:00-22:00 and 2 brands; it is Active and offered by UC1")
    void t11() {
        String name = "Q7 Hub " + Fixtures.key().substring(0, 4);
        HubDetail d = controller.createHub(new HubForm(name, "District 7", "1 Nguyen Van Linh", 12, LocalTime.of(10, 0),
                LocalTime.of(22, 0), List.of(1L, 2L)), Fixtures.ADMIN);
        assertThat(d.status()).isEqualTo(HubStatus.Active);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM hub_brand WHERE hub_id = ?", Integer.class, d.hubId())).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT updated_by FROM hub WHERE hub_id = ?", Long.class, d.hubId())).isEqualTo(Fixtures.ADMIN);
        long address = fx.address(Fixtures.LOCAL, d.hubId(), "2.0");
        assertThat(placeOrder.listEligibleHubs(address)).extracting(HubOption::hubId).contains(d.hubId());
    }

    @Test
    @DisplayName("T-12 FR13: capacity 0 and closing before opening give two errors and nothing is saved")
    void t12() {
        int before = jdbc.queryForObject("SELECT COUNT(*) FROM hub", Integer.class);
        assertThatThrownBy(() -> controller.createHub(new HubForm("Invalid Hub " + Fixtures.key().substring(0, 4), "District 7",
                "2 Test Road", 0, LocalTime.of(22, 0), LocalTime.of(10, 0), List.of(1L)), Fixtures.ADMIN))
                .isInstanceOfSatisfying(BusinessRuleException.class, e -> assertThat(e.getReasons()).containsExactly(
                        "Capacity must be greater than 0.", "Opening time must be before closing time."));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM hub", Integer.class)).isEqualTo(before);
    }

    @Test
    @DisplayName("T-13 PC4, PC5: archive is refused with 1 open order; after it closes the hub is Archived, hidden from UC1, still in UC4")
    void t13() {
        Scenario s = fx.hub(10);
        long a = fx.address(Fixtures.LOCAL, s.hubId(), "1.0");
        OrderConfirmation c = placeOrder.confirmOrder(fx.cod(Fixtures.key(), Fixtures.LOCAL, a, s, 1, 55_000 + 15_000 - 2_750));
        assertThat(c.placed()).as(String.valueOf(c.reasons())).isTrue();

        assertThatThrownBy(() -> controller.archiveHub(s.hubId(), Fixtures.ADMIN))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("1 open order");
        assertThat(jdbc.queryForObject("SELECT status FROM hub WHERE hub_id = ?", String.class, s.hubId())).isEqualTo("Active");

        controller.setHubStatus(s.hubId(), HubStatus.Paused, Fixtures.ADMIN); // pause first, then let the order finish
        kitchen.accept(c.orderId(), s.hubId());
        kitchen.startPreparing(c.orderId(), s.hubId());
        kitchen.markReady(c.orderId(), s.hubId());
        var d = delivery.claimOrder(c.orderId(), Fixtures.SHIPPER_A);
        delivery.confirmPickup(d.deliveryId(), Fixtures.SHIPPER_A);
        delivery.confirmDelivery(d.deliveryId(), Fixtures.SHIPPER_A, c.total());

        HubDetail archived = controller.archiveHub(s.hubId(), Fixtures.ADMIN);
        assertThat(archived.status()).isEqualTo(HubStatus.Archived);
        assertThat(archived.archivedAt()).isNotNull();
        assertThat(placeOrder.listEligibleHubs(a)).extracting(HubOption::hubId).doesNotContain(s.hubId());
        Report r = reports.generateReport(new ReportCriteria(ReportType.Sales, List.of(s.hubId()), LocalDate.now(), LocalDate.now()));
        assertThat(r.isEmpty()).isFalse();
        assertThat(((SalesReport) r).getGrossSales()).isEqualTo(c.total());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM hub WHERE hub_id = ?", Integer.class, s.hubId())).isEqualTo(1);
    }

    @Test
    @DisplayName("UC3 PC2, A-16: lowering capacity below the active orders is saved with a Busy warning")
    void lowerCapacityWarns() {
        Scenario s = fx.hub(10);
        long a = fx.address(Fixtures.LOCAL, s.hubId(), "1.0");
        fx.load(s.hubId(), a, 4);
        HubDetail d = controller.getHub(s.hubId());
        d.form().setMaxActiveOrders(3);
        HubDetail after = controller.updateHub(s.hubId(), d.form(), Fixtures.ADMIN);
        assertThat(after.warnings()).singleElement().asString().contains("Busy");
        assertThat(after.loadBand()).isEqualTo(LoadBand.Busy);
    }
}
