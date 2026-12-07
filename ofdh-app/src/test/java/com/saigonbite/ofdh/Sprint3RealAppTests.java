package com.saigonbite.ofdh;

import static com.saigonbite.ofdh.TestAuth.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.saigonbite.ofdh.controller.*;
import com.saigonbite.ofdh.controller.CustomerAccountController.AddressForm;
import com.saigonbite.ofdh.controller.PlaceOrderDtos.*;
import com.saigonbite.ofdh.dataaccess.*;
import com.saigonbite.ofdh.domain.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * End-to-end Sprint 3 verification: public storefront, 28-dish catalog, S2 Customer Account & Admin CRUD,
 * S3 Cancellation/Complaints/Office Staff Refunds & COD settlement, S4 90-day Archiving, and Live Polling API.
 * Author: 523H0009 (Le Duy Hai Dang).
 */
@SpringBootTest
class Sprint3RealAppTests {
    static final String SEED_PASSWORD = "SaigonBite123!";
    static final long OFFICE = 3L;
    @Autowired WebApplicationContext wac;
    @Autowired Fixtures fx;
    @Autowired PlaceOrderController placeOrder;
    @Autowired KitchenController kitchen;
    @Autowired DeliveryController delivery;
    @Autowired ReportController reports;
    @Autowired CustomerAccountController customerAccount;
    @Autowired CatalogAdminController catalogAdmin;
    @Autowired OrderSupportController support;
    @Autowired ArchiveController archive;
    @Autowired OrderRepository orders;
    @Autowired ComplaintRepository complaints;
    @Autowired RefundRepository refunds;
    @Autowired JdbcTemplate jdbc;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(springSecurity()).build();
    }

    @Test
    @DisplayName("Storefront: public / shows dishes across brands with real food photos and zero demo UI")
    void publicStorefrontAndCleanSignIn() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Saigon Coffee &amp; Tea")))
                .andExpect(content().string(containsString("Cà phê sữa đá")))
                .andExpect(content().string(containsString("SAVE10")))
                .andExpect(content().string(not(containsString("Quick demo"))));

        mvc.perform(get("/").param("hubId", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Phở bò tái")))
                .andExpect(content().string(containsString("/img/dishes/dish-01.jpg")))
                .andExpect(content().string(containsString("Cà phê sữa đá")));

        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Welcome back")))
                .andExpect(content().string(not(containsString("demo-roles"))));

        mvc.perform(formLogin("/signin").userParameter("email").user("office@saigonbite.test").password(SEED_PASSWORD))
                .andExpect(authenticated().withRoles("OFFICE"))
                .andExpect(redirectedUrl("/office"));
    }

    @Test
    @DisplayName("S2: customer updates profile and manages saved delivery addresses (add, edit, archive)")
    void customerAccountAndAddressesCrud() throws Exception {
        mvc.perform(get("/customer/account").with(as(9, "Customer", null))).andExpect(status().isOk());
        mvc.perform(get("/customer/account").with(as(4, "Kitchen", 1L))).andExpect(status().isForbidden());

        customerAccount.updateProfile(Fixtures.LOCAL, "Nguyen Minh Anh", "0909888777", null);
        assertThat(customerAccount.getProfile(Fixtures.LOCAL).vietnameseMobile()).isEqualTo("0909888777");

        DeliveryAddress added = customerAccount.addAddress(Fixtures.LOCAL,
                new AddressForm("Gym", "88 Vo Van Tan, Ward 6", "District 3", AddressType.Office, null));
        assertThat(placeOrder.listEligibleHubs(added.getAddressId())).isNotEmpty();

        customerAccount.updateAddress(Fixtures.LOCAL, added.getAddressId(),
                new AddressForm("Studio", "90 Vo Van Tan, Ward 6", "District 3", AddressType.Office, null));
        assertThat(customerAccount.getProfile(Fixtures.LOCAL).addresses())
                .anyMatch(a -> a.getAddressId().equals(added.getAddressId()) && "Studio".equals(a.getLabel()));

        customerAccount.archiveAddress(Fixtures.LOCAL, added.getAddressId());
        assertThat(customerAccount.getProfile(Fixtures.LOCAL).addresses())
                .noneMatch(a -> a.getAddressId().equals(added.getAddressId()));
    }

    @Test
    @DisplayName("S2: Admin manages brands, menu items, vouchers and staff accounts with role isolation")
    void adminReferenceDataCrud() throws Exception {
        mvc.perform(get("/admin/catalog").with(as(1, "Admin", null))).andExpect(status().isOk());
        mvc.perform(get("/admin/vouchers").with(as(1, "Admin", null))).andExpect(status().isOk());
        mvc.perform(get("/admin/staff").with(as(1, "Admin", null))).andExpect(status().isOk());
        mvc.perform(get("/admin/archive").with(as(1, "Admin", null))).andExpect(status().isOk());
        mvc.perform(get("/admin/catalog").with(as(3, "Office", null))).andExpect(status().isForbidden());

        String suffix = Fixtures.key().substring(0, 5);
        Brand brand = catalogAdmin.createBrand("Saigon Grill " + suffix, "Vietnamese");
        MenuItem dish = catalogAdmin.createMenuItem(brand.getBrandId(), "Bò lá lốt " + suffix, "Betel Leaf Beef " + suffix,
                "Charcoal grilled spiced beef", 68_000, "/img/dishes/dish-15.jpg", "Signature", List.of(1L));
        assertThat(placeOrder.getHubMenu(1L).items()).anyMatch(m -> m.itemId().equals(dish.getItemId()));

        String code = "TEST" + suffix.toUpperCase();
        Voucher v = catalogAdmin.createVoucher(code, DiscountType.Fixed, 15_000, 15_000, 40_000,
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(10), 20);
        assertThat(v.getCode()).isEqualTo(code);

        String staffEmail = "office." + suffix + "@saigonbite.test";
        StaffMember staff = catalogAdmin.createStaff(StaffRole.Office, "Tran Office " + suffix, staffEmail, "Office2026!", null, null);
        mvc.perform(formLogin("/signin").userParameter("email").user(staffEmail).password("Office2026!"))
                .andExpect(authenticated().withRoles("OFFICE"))
                .andExpect(redirectedUrl("/office"));

        assertThatThrownBy(() -> catalogAdmin.setStaffStatus(Fixtures.ADMIN, false, Fixtures.ADMIN))
                .isInstanceOf(BusinessRuleException.class);
        catalogAdmin.setStaffStatus(staff.getAccountId(), false, Fixtures.ADMIN);
        catalogAdmin.setMenuItemStatus(dish.getItemId(), false);
        catalogAdmin.setBrandStatus(brand.getBrandId(), false);
        catalogAdmin.setVoucherStatus(v.getVoucherId(), false);
    }

    @Test
    @DisplayName("S3: customer cancels before acceptance; online refund and complaints flow through Office Staff to UC4")
    void cancelComplaintsAndOfficeRefunds() throws Exception {
        mvc.perform(get("/office").with(as(3, "Office", null))).andExpect(status().isOk());
        mvc.perform(get("/office").with(as(9, "Customer", null))).andExpect(status().isForbidden());

        Fixtures.Scenario sc = fx.hub(5);
        long hub = sc.hubId();
        long item = sc.pho();
        long addr = fx.address(Fixtures.LOCAL, hub, "1.5");

        // 1) Cash order cancelled before acceptance -> Void
        QuoteResult qCash = placeOrder.priceOrder(new OrderDraft(Fixtures.LOCAL, addr, hub, List.of(new LineRequest(item, 1)), null));
        OrderConfirmation cCash = placeOrder.confirmOrder(new ConfirmOrderCommand(Fixtures.key(), Fixtures.LOCAL, addr, hub,
                List.of(new LineRequest(item, 1)), null, PaymentMethod.Cash, null, qCash.quote().total()));
        Order cancelledCash = support.cancelOrder(cCash.orderId(), Fixtures.LOCAL);
        assertThat(cancelledCash.getState()).isEqualTo(OrderState.Cancelled);
        assertThat(cancelledCash.getPayment().getStatus()).isEqualTo(PaymentStatus.Void);

        // 2) Online wallet order cancelled before acceptance -> RefundPending -> Office issues refund
        QuoteResult qWal = placeOrder.priceOrder(new OrderDraft(Fixtures.LOCAL, addr, hub, List.of(new LineRequest(item, 2)), null));
        OrderConfirmation cWal = placeOrder.confirmOrder(new ConfirmOrderCommand(Fixtures.key(), Fixtures.LOCAL, addr, hub,
                List.of(new LineRequest(item, 2)), null, PaymentMethod.Wallet, "0901234567", qWal.quote().total()));
        Order cancelledWal = support.cancelOrder(cWal.orderId(), Fixtures.LOCAL);
        assertThat(cancelledWal.getPayment().getStatus()).isEqualTo(PaymentStatus.RefundPending);
        Refund directRefund = support.processPendingRefund(cWal.orderId(), OFFICE, "Cancelled before cooking");
        assertThat(directRefund.getAmount()).isEqualTo(qWal.quote().total());
        assertThat(orders.findById(cWal.orderId()).orElseThrow().getPayment().getStatus()).isEqualTo(PaymentStatus.Refunded);

        // 3) Accepted order cannot be cancelled; after delivery, customer complains and Office approves refund
        QuoteResult qOnline = placeOrder.priceOrder(new OrderDraft(Fixtures.LOCAL, addr, hub, List.of(new LineRequest(item, 2)), null));
        OrderConfirmation cOnline = placeOrder.confirmOrder(new ConfirmOrderCommand(Fixtures.key(), Fixtures.LOCAL, addr, hub,
                List.of(new LineRequest(item, 2)), null, PaymentMethod.Wallet, "0901234567", qOnline.quote().total()));
        kitchen.accept(cOnline.orderId(), hub);
        assertThatThrownBy(() -> support.cancelOrder(cOnline.orderId(), Fixtures.LOCAL))
                .isInstanceOf(BusinessRuleException.class);
        kitchen.startPreparing(cOnline.orderId(), hub);
        kitchen.markReady(cOnline.orderId(), hub);
        var del = delivery.claimOrder(cOnline.orderId(), Fixtures.SHIPPER_A);
        delivery.confirmPickup(del.deliveryId(), Fixtures.SHIPPER_A);
        delivery.confirmDelivery(del.deliveryId(), Fixtures.SHIPPER_A, null);

        Complaint comp = support.submitComplaint(cOnline.orderId(), Fixtures.LOCAL, ComplaintType.WrongOrder, "Missing extra beef portion");
        support.approveComplaint(comp.getComplaintId(), OFFICE, 30_000L, "Verified partial refund");
        assertThat(complaints.findById(comp.getComplaintId()).orElseThrow().getStatus()).isEqualTo(ComplaintStatus.Approved);
        assertThat(refunds.findByOrderOrderId(cOnline.orderId())).hasSize(1);

        // Decline a second complaint with recorded reason
        Complaint comp2 = support.submitComplaint(cOnline.orderId(), Fixtures.LOCAL, ComplaintType.LateOrder, "Slightly delayed");
        support.declineComplaint(comp2.getComplaintId(), OFFICE, "Delivered within 25-minute SLA");
        assertThat(complaints.findById(comp2.getComplaintId()).orElseThrow().getStatus()).isEqualTo(ComplaintStatus.Declined);

        // 4) COD discrepancy settled by Office Staff
        QuoteResult qCod = placeOrder.priceOrder(new OrderDraft(Fixtures.LOCAL, addr, hub, List.of(new LineRequest(item, 1)), null));
        OrderConfirmation cCod = placeOrder.confirmOrder(new ConfirmOrderCommand(Fixtures.key(), Fixtures.LOCAL, addr, hub,
                List.of(new LineRequest(item, 1)), null, PaymentMethod.Cash, null, qCod.quote().total()));
        kitchen.accept(cCod.orderId(), hub);
        kitchen.startPreparing(cCod.orderId(), hub);
        kitchen.markReady(cCod.orderId(), hub);
        var delCod = delivery.claimOrder(cCod.orderId(), Fixtures.SHIPPER_A);
        delivery.confirmPickup(delCod.deliveryId(), Fixtures.SHIPPER_A);
        delivery.confirmDelivery(delCod.deliveryId(), Fixtures.SHIPPER_A, qCod.quote().total() - 10_000L);
        Complaint disc = complaints.findByOrderOrderId(cCod.orderId()).get(0);
        support.approveComplaint(disc.getComplaintId(), OFFICE, null, "Shipper remitted 10,000 VND at end of shift");
        assertThat(orders.findById(cCod.orderId()).orElseThrow().getPayment().getStatus()).isEqualTo(PaymentStatus.Collected);
    }

    @Test
    @DisplayName("S4: 90-day archiving archives old closed orders while keeping them in UC4 historical reports")
    void archiveOldClosedOrdersPreservesReports() {
        Fixtures.Scenario sc = fx.hub(5);
        long hub = sc.hubId();
        long addr = fx.address(Fixtures.LOCAL, hub, "1.5");
        QuoteResult q = placeOrder.priceOrder(new OrderDraft(Fixtures.LOCAL, addr, hub, List.of(new LineRequest(sc.pho(), 1)), null));
        OrderConfirmation c = placeOrder.confirmOrder(new ConfirmOrderCommand(Fixtures.key(), Fixtures.LOCAL, addr, hub,
                List.of(new LineRequest(sc.pho(), 1)), null, PaymentMethod.Cash, null, q.quote().total()));
        kitchen.accept(c.orderId(), hub);
        kitchen.startPreparing(c.orderId(), hub);
        kitchen.markReady(c.orderId(), hub);
        var d = delivery.claimOrder(c.orderId(), Fixtures.SHIPPER_A);
        delivery.confirmPickup(d.deliveryId(), Fixtures.SHIPPER_A);
        delivery.confirmDelivery(d.deliveryId(), Fixtures.SHIPPER_A, q.quote().total());

        // Backdate placed_at, closed_at, and payment.collected_at by 100 days
        LocalDateTime oldTime = LocalDateTime.now().minusDays(100);
        jdbc.update("UPDATE orders SET placed_at = ?, closed_at = ? WHERE order_id = ?", oldTime, oldTime, c.orderId());
        jdbc.update("UPDATE payment SET collected_at = ? WHERE order_id = ?", oldTime, c.orderId());

        int count = archive.archiveOlderThan(90);
        assertThat(count).isGreaterThanOrEqualTo(1);
        assertThat(orders.findById(c.orderId()).orElseThrow().getArchivedAt()).isNotNull();

        // UC4 report still includes the archived order (A-10, FR24)
        SalesReport sales = (SalesReport) reports.generateReport(
                new ReportCriteria(ReportType.Sales, List.of(hub), oldTime.toLocalDate(), oldTime.toLocalDate()));
        assertThat(sales.getGrossSales()).isEqualTo(q.quote().total());
    }

    @Test
    @DisplayName("Live polling JSON endpoints enforce roles and return accurate state snapshots")
    void livePollingApiEndpoints() throws Exception {
        Fixtures.Scenario sc = fx.hub(5);
        long hub = sc.hubId();
        long addr = fx.address(Fixtures.LOCAL, hub, "1.5");
        QuoteResult q = placeOrder.priceOrder(new OrderDraft(Fixtures.LOCAL, addr, hub, List.of(new LineRequest(sc.pho(), 1)), null));
        OrderConfirmation c = placeOrder.confirmOrder(new ConfirmOrderCommand(Fixtures.key(), Fixtures.LOCAL, addr, hub,
                List.of(new LineRequest(sc.pho(), 1)), null, PaymentMethod.Cash, null, q.quote().total()));

        mvc.perform(get("/api/customer/orders/" + c.orderId() + "/status").with(as(9, "Customer", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("PendingKitchen"))
                .andExpect(jsonPath("$.open").value(true));

        // Another customer gets 404, kitchen gets 403
        mvc.perform(get("/api/customer/orders/" + c.orderId() + "/status").with(as(10, "Customer", null)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/customer/orders/" + c.orderId() + "/status").with(as(4, "Kitchen", 1L)))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/kitchen/queue/summary").with(as(4, "Kitchen", hub)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingCount").value(1));
        mvc.perform(get("/api/kitchen/queue/summary").with(as(9, "Customer", null)))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/shipper/ready/summary").with(as(7, "Shipper", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readyCount").isNumber());
        mvc.perform(get("/api/shipper/ready/summary").with(as(9, "Customer", null)))
                .andExpect(status().isForbidden());
    }
}
