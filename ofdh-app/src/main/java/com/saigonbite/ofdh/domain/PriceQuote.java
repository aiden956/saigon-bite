package com.saigonbite.ofdh.domain;

import java.math.BigDecimal;

/** The full price shown before confirmation (FR2). Whole VND. Author: 523H0009. */
public record PriceQuote(long foodSubtotal, long deliveryFee, long discount, DiscountSource discountSource, long total,
                         BigDecimal distanceKm) {
}
