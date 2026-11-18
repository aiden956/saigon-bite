package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/** Association class Hub - MenuItem: whether the item is available at that hub today (FR1, S1). Author: 523H0009. */
@Entity
@IdClass(HubMenuItem.Key.class)
public class HubMenuItem {
    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hub_id")
    private Hub hub;
    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id")
    private MenuItem item;
    @Column(name = "is_available")
    private boolean available;
    private LocalDateTime updatedAt;

    protected HubMenuItem() {
    }

    public HubMenuItem(Hub hub, MenuItem item, boolean available, LocalDateTime now) {
        this.hub = hub;
        this.item = item;
        this.available = available;
        this.updatedAt = now;
    }

    public boolean isAvailable() {
        return available && item.getStatus() == RecordStatus.Active;
    }

    /** S1: kitchen staff switch an item on or off at their own hub. */
    public void setAvailability(boolean available, LocalDateTime now) {
        this.available = available;
        this.updatedAt = now;
    }

    public Hub getHub() { return hub; }
    public MenuItem getItem() { return item; }

    /** Composite key (hub_id, item_id). */
    public static class Key implements Serializable {
        private Long hub;
        private Long item;

        public Key() {
        }

        public Key(Long hub, Long item) {
            this.hub = hub;
            this.item = item;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(hub, k.hub) && Objects.equals(item, k.item);
        }

        @Override
        public int hashCode() {
            return Objects.hash(hub, item);
        }
    }
}
