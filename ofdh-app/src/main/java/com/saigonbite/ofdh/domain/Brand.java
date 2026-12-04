package com.saigonbite.ofdh.domain;

import jakarta.persistence.*;

/** An online-only brand cooked by one or more hubs. Author: 523H0009. */
@Entity
public class Brand {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long brandId;
    private String name;
    private String cuisine;
    @Enumerated(EnumType.STRING)
    private RecordStatus status = RecordStatus.Active;

    protected Brand() {
    }

    public Brand(String name, String cuisine) {
        this.name = name;
        this.cuisine = cuisine;
    }

    public void update(String name, String cuisine) {
        this.name = name;
        this.cuisine = cuisine;
    }

    public void archive() { this.status = RecordStatus.Archived; }
    public void activate() { this.status = RecordStatus.Active; }

    public Long getBrandId() { return brandId; }
    public String getName() { return name; }
    public String getCuisine() { return cuisine; }
    public RecordStatus getStatus() { return status; }
}
