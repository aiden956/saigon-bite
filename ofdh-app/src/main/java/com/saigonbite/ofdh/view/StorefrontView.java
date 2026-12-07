package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.PlaceOrderController;
import com.saigonbite.ofdh.controller.PlaceOrderDtos.HubMenu;
import com.saigonbite.ofdh.controller.PlaceOrderDtos.MenuEntry;
import com.saigonbite.ofdh.dataaccess.HubRepository;
import com.saigonbite.ofdh.dataaccess.OrderRepository;
import com.saigonbite.ofdh.dataaccess.VoucherRepository;
import com.saigonbite.ofdh.domain.Hub;
import com.saigonbite.ofdh.domain.HubStatus;
import com.saigonbite.ofdh.domain.LoadBand;
import com.saigonbite.ofdh.domain.RecordStatus;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Public SaigonBite storefront at /. Visitors and customers can browse active kitchen hubs, search dishes across all
 * brands, inspect active vouchers, and build a cart before signing in to check out. Author: 523H0009.
 */
@Controller
public class StorefrontView {
    private final HubRepository hubs;
    private final OrderRepository orders;
    private final PlaceOrderController placeOrder;
    private final VoucherRepository vouchers;
    private final Clock clock;

    public StorefrontView(HubRepository hubs, OrderRepository orders, PlaceOrderController placeOrder,
                          VoucherRepository vouchers, Clock clock) {
        this.hubs = hubs;
        this.orders = orders;
        this.placeOrder = placeOrder;
        this.vouchers = vouchers;
        this.clock = clock;
    }

    public record PublicHub(Long hubId, String name, String district, String addressText, String hours,
                            LoadBand loadBand, int loadPercent, boolean selectable) {}

    @GetMapping("/")
    @Transactional(readOnly = true)
    public String storefront(@RequestParam(required = false) Long hubId, Model model) {
        List<PublicHub> activeHubs = hubs.findByStatusOrderByName(HubStatus.Active).stream().map(h -> {
            int active = orders.countActiveByHub(h.getHubId());
            String hours = h.getOpeningTime().toString().substring(0, 5) + " – " + h.getClosingTime().toString().substring(0, 5);
            return new PublicHub(h.getHubId(), h.getName(), h.getDistrict(), h.getAddressText(), hours,
                    h.loadBand(active), h.loadPercent(active), h.acceptsNewOrder(active));
        }).toList();

        Long selectedHubId = hubId;
        if (selectedHubId == null && !activeHubs.isEmpty()) {
            selectedHubId = activeHubs.stream()
                    .filter(PublicHub::selectable)
                    .max(java.util.Comparator.comparingInt((PublicHub h) -> placeOrder.getHubMenu(h.hubId()).items().size())
                            .thenComparing(PublicHub::hubId, java.util.Comparator.reverseOrder()))
                    .map(PublicHub::hubId)
                    .orElse(activeHubs.get(0).hubId());
        }

        model.addAttribute("hubs", activeHubs);
        model.addAttribute("selectedHubId", selectedHubId);
        if (selectedHubId != null) {
            HubMenu menu = placeOrder.getHubMenu(selectedHubId);
            model.addAttribute("menu", menu);
            model.addAttribute("brands", menu.items().stream().map(MenuEntry::brand).distinct().toList());
            model.addAttribute("tags", menu.items().stream().map(MenuEntry::tags)
                    .filter(t -> t != null && !t.isBlank()).distinct().toList());
        }
        LocalDate today = LocalDate.now(clock);
        model.addAttribute("vouchers", vouchers.findAll().stream()
                .filter(v -> v.getStatus() == RecordStatus.Active && !today.isBefore(v.getValidFrom())
                        && !today.isAfter(v.getValidTo()) && v.getUsedCount() < v.getUsageLimit())
                .limit(4).toList());
        return "storefront";
    }
}
