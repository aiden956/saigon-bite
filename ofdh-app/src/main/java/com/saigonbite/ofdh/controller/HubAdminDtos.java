package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.domain.Hub;
import com.saigonbite.ofdh.domain.HubForm;
import com.saigonbite.ofdh.domain.HubStatus;
import com.saigonbite.ofdh.domain.LoadBand;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** Data passed between the hub views and HubAdminController (UC3). Author: 523H0009. */
public final class HubAdminDtos {
    private HubAdminDtos() {
    }

    public record HubRow(Long hubId, String name, String district, int capacity, int activeOrders, LoadBand loadBand,
                         HubStatus status, LocalTime openingTime, LocalTime closingTime, String brands) {}

    public record HubDetail(Long hubId, String name, HubStatus status, int activeOrders, int openOrders, LoadBand loadBand,
                            HubForm form, LocalDateTime updatedAt, Long updatedBy, LocalDateTime archivedAt,
                            List<String> warnings) {
        static HubDetail of(Hub h, int active, int open, List<String> warnings) {
            return new HubDetail(h.getHubId(), h.getName(), h.getStatus(), active, open, h.loadBand(active), HubForm.of(h),
                    h.getUpdatedAt(), h.getUpdatedBy(), h.getArchivedAt(), warnings);
        }
    }
}
