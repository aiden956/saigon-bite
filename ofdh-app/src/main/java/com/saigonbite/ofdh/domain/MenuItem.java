package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;

/** A menu item of a brand, with Vietnamese and English names for tourists. Prices are whole VND (A-19). Author: 523H0009. */
@Entity
public class MenuItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long itemId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "brand_id")
    private Brand brand;
    private String nameVi;
    private String nameEn;
    private String description;
    private long price;
    @Enumerated(EnumType.STRING)
    private RecordStatus status = RecordStatus.Active;

    protected MenuItem() {
    }

    public MenuItem(Brand brand, String nameVi, String nameEn, long price) {
        this.brand = brand;
        this.nameVi = nameVi;
        this.nameEn = nameEn;
        this.price = price;
    }

    /** S2 maintenance: a new price applies to new orders only; stored lines keep their snapshot (UC1 PC2). */
    public void changePrice(long newPrice) {
        if (newPrice <= 0) throw new BusinessRuleException("Price must be positive.");
        this.price = newPrice;
    }

    public Long getItemId() { return itemId; }
    public Brand getBrand() { return brand; }
    public String getNameVi() { return nameVi; }
    public String getNameEn() { return nameEn; }
    public String getDescription() { return description; }
    public long getPrice() { return price; }
    public RecordStatus getStatus() { return status; }
}
