package com.saigonbite.ofdh.domain;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Data entered on the hub form (UC3). A plain value object, bound by HubFormView. Author: 523H0009. */
public class HubForm {
    private String name;
    private String district;
    private String addressText;
    private Integer maxActiveOrders;
    private LocalTime openingTime;
    private LocalTime closingTime;
    private List<Long> brandIds = new ArrayList<>();

    public HubForm() {
    }

    public HubForm(String name, String district, String addressText, Integer maxActiveOrders, LocalTime openingTime,
                   LocalTime closingTime, List<Long> brandIds) {
        this.name = name;
        this.district = district;
        this.addressText = addressText;
        this.maxActiveOrders = maxActiveOrders;
        this.openingTime = openingTime;
        this.closingTime = closingTime;
        this.brandIds = brandIds == null ? new ArrayList<>() : new ArrayList<>(brandIds);
    }

    public static HubForm of(Hub h) {
        return new HubForm(h.getName(), h.getDistrict(), h.getAddressText(), h.getMaxActiveOrders(), h.getOpeningTime(),
                h.getClosingTime(), h.getBrands().stream().map(Brand::getBrandId).toList());
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getAddressText() { return addressText; }
    public void setAddressText(String addressText) { this.addressText = addressText; }
    public Integer getMaxActiveOrders() { return maxActiveOrders; }
    public void setMaxActiveOrders(Integer maxActiveOrders) { this.maxActiveOrders = maxActiveOrders; }
    public LocalTime getOpeningTime() { return openingTime; }
    public void setOpeningTime(LocalTime openingTime) { this.openingTime = openingTime; }
    public LocalTime getClosingTime() { return closingTime; }
    public void setClosingTime(LocalTime closingTime) { this.closingTime = closingTime; }
    public List<Long> getBrandIds() { return brandIds; }
    public void setBrandIds(List<Long> brandIds) { this.brandIds = brandIds == null ? new ArrayList<>() : brandIds; }
}
