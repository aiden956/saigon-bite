package com.saigonbite.ofdh.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Domain service that prices an order (UC1). The figures are configuration (application.yml, prefix ofdh.pricing),
 * so a client answer to Q1/Q2 changes data, not code (R3). Author: 523H0009.
 */
@Component
public class PricingPolicy {
    private final long baseFee;
    private final BigDecimal baseKm;
    private final long perKmFee;
    private final BigDecimal maxDistanceKm;
    private final BigDecimal quietRate;
    private final long quietCap;

    public PricingPolicy(@Value("${ofdh.pricing.base-fee:15000}") long baseFee,
                         @Value("${ofdh.pricing.base-km:2}") BigDecimal baseKm,
                         @Value("${ofdh.pricing.per-km-fee:5000}") long perKmFee,
                         @Value("${ofdh.pricing.max-distance-km:5}") BigDecimal maxDistanceKm,
                         @Value("${ofdh.pricing.quiet-rate:0.05}") BigDecimal quietRate,
                         @Value("${ofdh.pricing.quiet-cap:20000}") long quietCap) {
        this.baseFee = baseFee;
        this.baseKm = baseKm;
        this.perKmFee = perKmFee;
        this.maxDistanceKm = maxDistanceKm;
        this.quietRate = quietRate;
        this.quietCap = quietCap;
    }

    /** A-02: VND 15,000 for the first 2 km plus VND 5,000 per started extra km. */
    public long deliveryFee(BigDecimal km) {
        BigDecimal extra = km.subtract(baseKm).max(BigDecimal.ZERO);
        return baseFee + perKmFee * extra.setScale(0, RoundingMode.CEILING).longValue();
    }

    public boolean withinRange(BigDecimal km) {
        return km.compareTo(maxDistanceKm) <= 0;
    }

    public BigDecimal getMaxDistanceKm() {
        return maxDistanceKm;
    }

    /**
     * FR2: food subtotal from the current menu prices, delivery fee by distance, and one discount: the voucher or the
     * quiet-hub incentive (5 %, capped), whichever is larger (A-04). The voucher must already be checked as valid.
     */
    public PriceQuote quote(List<HubMenuItem> items, List<LineRequest> lines, BigDecimal km, Voucher voucher, boolean quiet) {
        Map<Long, MenuItem> byId = items.stream().map(HubMenuItem::getItem)
                .collect(Collectors.toMap(MenuItem::getItemId, Function.identity()));
        long subtotal = 0;
        for (LineRequest l : lines) {
            MenuItem m = byId.get(l.itemId());
            if (m == null) throw new BusinessRuleException("Item " + l.itemId() + " is not on this hub's menu.");
            subtotal += m.getPrice() * l.quantity();
        }
        long fee = deliveryFee(km);
        long voucherDiscount = voucher == null ? 0 : voucher.discountFor(subtotal);
        long quietDiscount = quiet ? Math.min(quietRate.multiply(BigDecimal.valueOf(subtotal))
                .setScale(0, RoundingMode.DOWN).longValue(), quietCap) : 0;
        DiscountSource source = DiscountSource.None;
        long discount = 0;
        if (voucherDiscount > 0 && voucherDiscount >= quietDiscount) {
            source = DiscountSource.Voucher;
            discount = voucherDiscount;
        } else if (quietDiscount > 0) {
            source = DiscountSource.QuietHub;
            discount = quietDiscount;
        }
        return new PriceQuote(subtotal, fee, discount, source, subtotal + fee - discount, km);
    }
}
