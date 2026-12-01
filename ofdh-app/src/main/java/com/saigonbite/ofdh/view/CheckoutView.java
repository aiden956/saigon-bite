package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.PlaceOrderController;
import com.saigonbite.ofdh.controller.PlaceOrderDtos.*;
import com.saigonbite.ofdh.dataaccess.DeliveryAddressRepository;
import com.saigonbite.ofdh.dataaccess.OrderRepository;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import com.saigonbite.ofdh.domain.LineRequest;
import com.saigonbite.ofdh.domain.Order;
import com.saigonbite.ofdh.domain.PaymentMethod;
import java.util.*;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/**
 * Boundary for UC1 (checkout pages). Each page step sends one SSD message to PlaceOrderController:
 * address -> listEligibleHubs, hub -> getHubMenu, "See price" -> priceOrder, "Confirm order" -> confirmOrder.
 * Author: 523H0009 (Le Duy Hai Dang).
 */
@Controller
@RequestMapping("/customer")
public class CheckoutView {
    private final PlaceOrderController controller;
    private final DeliveryAddressRepository addresses;
    private final OrderRepository orders;

    public CheckoutView(PlaceOrderController controller, DeliveryAddressRepository addresses, OrderRepository orders) {
        this.controller = controller;
        this.addresses = addresses;
        this.orders = orders;
    }

    @GetMapping("/order")
    @Transactional(readOnly = true)
    public String start(@RequestParam(required = false) Long addressId, @RequestParam(required = false) Long hubId,
                        @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, Model model) {
        model.addAttribute("addresses", addresses.findActiveByCustomer(user.accountId()));
        model.addAttribute("addressId", addressId);
        if (addressId != null) {
            model.addAttribute("hubs", controller.listEligibleHubs(addressId)); // showHubs
        }
        if (addressId != null && hubId != null) {
            HubMenu menu = controller.getHubMenu(hubId); // showMenu
            model.addAttribute("menu", menu);
            model.addAttribute("brands", menu.items().stream().map(MenuEntry::brand).distinct().toList());
            model.addAttribute("hubId", hubId);
        }
        return "checkout";
    }

    @PostMapping("/order/quote")
    public String quote(@RequestParam Long addressId, @RequestParam Long hubId, @RequestParam(required = false) String voucherCode,
                        @RequestParam Map<String, String> params, @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user,
                        Model model) {
        List<LineRequest> lines = lines(params);
        QuoteResult q = controller.priceOrder(new OrderDraft(user.accountId(), addressId, hubId, lines, voucherCode));
        model.addAttribute("result", q); // showQuote or showErrors
        model.addAttribute("addressId", addressId);
        model.addAttribute("hubId", hubId);
        HubMenu menu = controller.getHubMenu(hubId);
        model.addAttribute("menu", menu);
        model.addAttribute("lines", lines);
        model.addAttribute("cart", cartLines(menu, lines));
        model.addAttribute("voucherCode", voucherCode);
        model.addAttribute("key", UUID.randomUUID().toString()); // idempotency key for this quote
        model.addAttribute("methods", controller.paymentMethodsFor(user.accountId(), addressId));
        return "quote";
    }

    @PostMapping("/order/confirm")
    public String confirm(@RequestParam String key, @RequestParam Long addressId, @RequestParam Long hubId,
                          @RequestParam(required = false) String voucherCode, @RequestParam PaymentMethod method,
                          @RequestParam(required = false) String token, @RequestParam long shownTotal,
                          @RequestParam Map<String, String> params, @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user,
                          Model model) {
        OrderConfirmation c = controller.confirmOrder(new ConfirmOrderCommand(key, user.accountId(), addressId, hubId,
                lines(params), voucherCode, method, token, shownTotal));
        model.addAttribute("c", c); // showConfirmation or showErrors
        model.addAttribute("addressId", addressId);
        return "confirmation";
    }

    @GetMapping("/orders")
    @Transactional(readOnly = true)
    public String myOrders(@SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, Model model) {
        List<Order> list = orders.findByCustomer(user.accountId());
        list.forEach(o -> o.getPayment().getStatus()); // load inside the transaction
        model.addAttribute("orders", list.stream().limit(30).toList());
        return "my-orders";
    }

    @GetMapping("/orders/{orderId}")
    @Transactional(readOnly = true)
    public String receipt(@PathVariable Long orderId, @SessionAttribute(CurrentUser.SESSION_KEY) CurrentUser user, Model model) {
        Order o = orders.findById(orderId).filter(x -> x.getCustomer().getAccountId().equals(user.accountId()))
                .orElseThrow(() -> new BusinessRuleException("Order not found."));
        o.getLines().size();
        o.getPayment().getStatus();
        o.getHub().getName();
        model.addAttribute("o", o);
        return "receipt";
    }

    /** Display rows for the order summary next to the price: the menu entry of each line with its quantity. */
    public record CartLine(String brand, String nameVi, String nameEn, int quantity, long unitPrice) {
        public long lineTotal() { return unitPrice * quantity; }
    }

    static List<CartLine> cartLines(HubMenu menu, List<LineRequest> lines) {
        Map<Long, MenuEntry> byId = new HashMap<>();
        menu.items().forEach(m -> byId.put(m.itemId(), m));
        return lines.stream().filter(l -> byId.containsKey(l.itemId())).map(l -> {
            MenuEntry m = byId.get(l.itemId());
            return new CartLine(m.brand(), m.nameVi(), m.nameEn(), l.quantity(), m.price());
        }).toList();
    }

    /** Cart quantities arrive as qty_<itemId> fields. */
    static List<LineRequest> lines(Map<String, String> params) {
        List<LineRequest> lines = new ArrayList<>();
        params.forEach((k, v) -> {
            if (k.startsWith("qty_") && v != null && !v.isBlank()) {
                int q = Integer.parseInt(v.trim());
                if (q > 0) lines.add(new LineRequest(Long.valueOf(k.substring(4)), q));
            }
        });
        lines.sort(Comparator.comparing(LineRequest::itemId));
        return lines;
    }
}
