package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

/** A saved delivery address, part of its Customer (composition). Author: 523H0009. */
@Entity
public class DeliveryAddress {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long addressId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;
    private String label;
    private String addressText;
    private String district;
    @Enumerated(EnumType.STRING)
    private AddressType addressType;
    private String hotelName;
    private BigDecimal fixtureLatitude;
    private BigDecimal fixtureLongitude;
    @Enumerated(EnumType.STRING)
    private RecordStatus status = RecordStatus.Active;

    protected DeliveryAddress() {
    }

    public DeliveryAddress(Customer customer, String label, String addressText, String district, AddressType type) {
        this.customer = customer;
        this.label = label;
        this.addressText = addressText;
        this.district = district;
        this.addressType = type;
    }

    /** A hotel address of a tourist names the hotel (shown to the shipper). */
    public DeliveryAddress(Customer customer, String label, String addressText, String district, AddressType type, String hotelName) {
        this(customer, label, addressText, district, type);
        this.hotelName = hotelName;
    }

    public void update(String label, String addressText, String district, AddressType type, String hotelName) {
        this.label = label;
        this.addressText = addressText;
        this.district = district;
        this.addressType = type;
        this.hotelName = type == AddressType.Hotel ? hotelName : null;
    }

    public void archive() {
        this.status = RecordStatus.Archived;
    }

    /** Text copied into the order so that a later edit of the address does not change it. */
    public String snapshot() {
        return addressText + ", " + district + (hotelName != null ? " (" + hotelName + ")" : "");
    }

    public boolean belongsTo(Long customerId) {
        return customer.getAccountId().equals(customerId);
    }

    public Long getAddressId() { return addressId; }
    public Customer getCustomer() { return customer; }
    public String getLabel() { return label; }
    public String getAddressText() { return addressText; }
    public String getDistrict() { return district; }
    public AddressType getAddressType() { return addressType; }
    public String getHotelName() { return hotelName; }
    public RecordStatus getStatus() { return status; }
}
