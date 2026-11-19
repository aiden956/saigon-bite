package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;

/** Association class Order - MenuItem with name and price snapshots (UC1 PC2). Author: 523H0009. */
@Entity
public class OrderLine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orderLineId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id")
    private MenuItem item;
    private int quantity;
    private String itemNameSnapshot;
    private long unitPriceSnapshot;
    private long lineTotal;
    @Enumerated(EnumType.STRING)
    private FulfilmentStatus fulfilmentStatus = FulfilmentStatus.Ok;

    protected OrderLine() {
    }

    OrderLine(Order order, MenuItem item, int quantity) {
        if (quantity <= 0) throw new BusinessRuleException("Quantity must be at least 1.");
        this.order = order;
        this.item = item;
        this.quantity = quantity;
        this.itemNameSnapshot = item.getNameEn();
        this.unitPriceSnapshot = item.getPrice();
        this.lineTotal = item.getPrice() * quantity;
    }

    public Long getOrderLineId() { return orderLineId; }
    public MenuItem getItem() { return item; }
    public int getQuantity() { return quantity; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public long getUnitPriceSnapshot() { return unitPriceSnapshot; }
    public long getLineTotal() { return lineTotal; }
    public FulfilmentStatus getFulfilmentStatus() { return fulfilmentStatus; }
}
