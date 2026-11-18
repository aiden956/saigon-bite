package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A cooking hub (UC3 main object; read by UC1, S1 and UC4). Validation lives here (information expert), so the same
 * rules apply on create and edit (PC1, PC2). Active, Paused and Archived are stored; Quiet, Normal and Busy are derived.
 * Author: 523H0009.
 */
@Entity
public class Hub {
    /** A-03: a hub is quiet below 30 % of its capacity. */
    public static final double QUIET_SHARE = 0.30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long hubId;
    private String name;
    private String district;
    private String addressText;
    private BigDecimal fixtureLatitude;
    private BigDecimal fixtureLongitude;
    private int maxActiveOrders;
    private LocalTime openingTime;
    private LocalTime closingTime;
    @Enumerated(EnumType.STRING)
    private HubStatus status;
    private Long updatedBy;
    private LocalDateTime updatedAt;
    private LocalDateTime archivedAt;
    @Version
    private int version;
    @ManyToMany
    @JoinTable(name = "hub_brand", joinColumns = @JoinColumn(name = "hub_id"), inverseJoinColumns = @JoinColumn(name = "brand_id"))
    @OrderBy("name")
    private Set<Brand> brands = new LinkedHashSet<>();

    protected Hub() {
    }

    /** UC3 create (PC1). Throws when the form breaks a rule, so nothing is saved. */
    public static Hub create(HubForm f, List<Brand> brands, Long adminId, LocalDateTime now) {
        Hub h = new Hub();
        h.status = HubStatus.Active;
        h.apply(f, brands, adminId, now);
        return h;
    }

    /** UC3 edit (PC2): orders already placed keep their hub and prices, because they hold snapshots. */
    public void updateSettings(HubForm f, List<Brand> brands, Long adminId, LocalDateTime now) {
        if (status == HubStatus.Archived) {
            throw new BusinessRuleException("An archived hub cannot be edited.");
        }
        apply(f, brands, adminId, now);
    }

    private void apply(HubForm f, List<Brand> brands, Long adminId, LocalDateTime now) {
        List<String> errors = validate(f, brands);
        if (!errors.isEmpty()) {
            throw new BusinessRuleException(errors);
        }
        name = f.getName().trim();
        district = f.getDistrict().trim();
        addressText = f.getAddressText().trim();
        maxActiveOrders = f.getMaxActiveOrders();
        openingTime = f.getOpeningTime();
        closingTime = f.getClosingTime();
        this.brands = new LinkedHashSet<>(brands);
        touch(adminId, now);
    }

    /** FR13: positive capacity, opening before closing, at least one active brand, required texts. */
    public static List<String> validate(HubForm f, List<Brand> brands) {
        List<String> errors = new ArrayList<>();
        if (f.getName() == null || f.getName().isBlank()) errors.add("Name is required.");
        if (f.getDistrict() == null || f.getDistrict().isBlank()) errors.add("District is required.");
        if (f.getAddressText() == null || f.getAddressText().isBlank()) errors.add("Address is required.");
        if (f.getMaxActiveOrders() == null || f.getMaxActiveOrders() <= 0) errors.add("Capacity must be greater than 0.");
        if (f.getOpeningTime() == null || f.getClosingTime() == null) {
            errors.add("Opening and closing times are required.");
        } else if (!f.getOpeningTime().isBefore(f.getClosingTime())) {
            errors.add("Opening time must be before closing time.");
        }
        if (brands == null || brands.isEmpty()) errors.add("Choose at least one active brand.");
        return errors;
    }

    /** PC3 pause. */
    public void pause(Long adminId, LocalDateTime now) {
        if (status != HubStatus.Active) throw new BusinessRuleException("Only an active hub can be paused.");
        status = HubStatus.Paused;
        touch(adminId, now);
    }

    /** PC3 resume. */
    public void resume(Long adminId, LocalDateTime now) {
        if (status != HubStatus.Paused) throw new BusinessRuleException("Only a paused hub can be resumed.");
        status = HubStatus.Active;
        touch(adminId, now);
    }

    /** PC4 archive; the caller has checked that the hub has no open orders (A-15). No hub is ever deleted (PC5). */
    public void archive(Long adminId, LocalDateTime at) {
        if (status == HubStatus.Archived) throw new BusinessRuleException("The hub is already archived.");
        status = HubStatus.Archived;
        archivedAt = at;
        touch(adminId, at);
    }

    private void touch(Long adminId, LocalDateTime now) {
        updatedBy = adminId;
        updatedAt = now;
    }

    /** FR4, FR14: only an active hub below its capacity takes a new order. */
    public boolean acceptsNewOrder(int activeOrders) {
        return status == HubStatus.Active && activeOrders < maxActiveOrders;
    }

    public boolean isQuiet(int activeOrders) {
        return loadBand(activeOrders) == LoadBand.Quiet;
    }

    /** The choice node of the Hub state machine (2.2.3). */
    public LoadBand loadBand(int activeOrders) {
        if (activeOrders >= maxActiveOrders) return LoadBand.Busy;
        if (activeOrders < QUIET_SHARE * maxActiveOrders) return LoadBand.Quiet;
        return LoadBand.Normal;
    }

    public int loadPercent(int activeOrders) {
        return (int) Math.round(100.0 * activeOrders / maxActiveOrders);
    }

    public Long getHubId() { return hubId; }
    public String getName() { return name; }
    public String getDistrict() { return district; }
    public String getAddressText() { return addressText; }
    public int getMaxActiveOrders() { return maxActiveOrders; }
    public LocalTime getOpeningTime() { return openingTime; }
    public LocalTime getClosingTime() { return closingTime; }
    public HubStatus getStatus() { return status; }
    public Long getUpdatedBy() { return updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public LocalDateTime getArchivedAt() { return archivedAt; }
    public Set<Brand> getBrands() { return brands; }
}
