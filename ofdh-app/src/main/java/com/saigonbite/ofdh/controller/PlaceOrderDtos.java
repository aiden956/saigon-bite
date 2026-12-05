package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.domain.LineRequest;
import com.saigonbite.ofdh.domain.LoadBand;
import com.saigonbite.ofdh.domain.PaymentMethod;
import com.saigonbite.ofdh.domain.PriceQuote;
import java.math.BigDecimal;
import java.util.List;

/** Data passed between CheckoutView and PlaceOrderController (UC1 SSD messages). Author: 523H0009. */
public final class PlaceOrderDtos {
    private PlaceOrderDtos() {
    }

    /** listEligibleHubs result row. */
    public record HubOption(Long hubId, String name, String district, BigDecimal distanceKm, LoadBand loadBand,
                            int loadPercent, boolean selectable) {}

    /** getHubMenu result row. */
    public record MenuEntry(Long itemId, String brand, String nameVi, String nameEn, String description, long price,
                            String imagePath, String tags) {
        public MenuEntry(Long itemId, String brand, String nameVi, String nameEn, String description, long price) {
            this(itemId, brand, nameVi, nameEn, description, price, null, null);
        }
    }

    public record HubMenu(Long hubId, String hubName, List<MenuEntry> items) {}

    /** priceOrder input. */
    public record OrderDraft(Long customerId, Long addressId, Long hubId, List<LineRequest> lines, String voucherCode) {}

    /** priceOrder result: the quote, or the reasons it cannot be ordered, with quieter hubs to suggest (FR4). */
    public record QuoteResult(PriceQuote quote, List<String> reasons, List<HubOption> alternatives) {
        public boolean ok() { return reasons.isEmpty(); }
    }

    /** confirmOrder input. The key is created when the quote is shown; shownTotal is the price the customer saw. */
    public record ConfirmOrderCommand(String key, Long customerId, Long addressId, Long hubId, List<LineRequest> lines,
                                      String voucherCode, PaymentMethod method, String cardOrWalletToken, long shownTotal) {}

    public enum Outcome { Placed, AlreadyPlaced, Refused, PriceChanged, PaymentFailed }

    /** confirmOrder result. */
    public record OrderConfirmation(Outcome outcome, Long orderId, String state, long total, List<String> reasons,
                                    List<HubOption> alternatives, PriceQuote newQuote) {
        public boolean placed() { return outcome == Outcome.Placed || outcome == Outcome.AlreadyPlaced; }
    }
}
