package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.controller.HubAdminDtos.HubDetail;
import com.saigonbite.ofdh.controller.HubAdminDtos.HubRow;
import com.saigonbite.ofdh.dataaccess.BrandRepository;
import com.saigonbite.ofdh.dataaccess.HubRepository;
import com.saigonbite.ofdh.dataaccess.OrderRepository;
import com.saigonbite.ofdh.domain.*;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case controller for UC3 Manage hubs and kitchen capacity (create, view, edit, pause/resume, archive).
 * adminId comes from the signed-in session. Author: 523H0009 (Le Duy Hai Dang).
 */
@Service
@Transactional
public class HubAdminController {
    private final HubRepository hubs;
    private final BrandRepository brands;
    private final OrderRepository orders;
    private final Clock clock;

    public HubAdminController(HubRepository hubs, BrandRepository brands, OrderRepository orders, Clock clock) {
        this.hubs = hubs;
        this.brands = brands;
        this.orders = orders;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<HubRow> listHubs(HubStatus status) {
        List<Hub> list = status == null ? hubs.findAllByOrderByName() : hubs.findByStatusOrderByName(status);
        return list.stream().map(h -> {
            int active = orders.countActiveByHub(h.getHubId());
            return new HubRow(h.getHubId(), h.getName(), h.getDistrict(), h.getMaxActiveOrders(), active, h.loadBand(active),
                    h.getStatus(), h.getOpeningTime(), h.getClosingTime(),
                    h.getBrands().stream().map(Brand::getName).collect(Collectors.joining(", ")));
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Brand> activeBrands() {
        return brands.findAllActive();
    }

    /** PC1. A duplicate name or an invalid form throws BusinessRuleException, so nothing is saved. */
    public HubDetail createHub(HubForm form, Long adminId) {
        List<String> errors = new ArrayList<>();
        if (form.getName() != null && hubs.existsByNameIgnoreCase(form.getName().trim())) {
            errors.add("A hub named \"" + form.getName().trim() + "\" already exists.");
        }
        List<Brand> chosen = form.getBrandIds().isEmpty() ? List.of() : brands.findAllActiveById(form.getBrandIds());
        errors.addAll(Hub.validate(form, chosen));
        if (!errors.isEmpty()) throw new BusinessRuleException(errors);
        Hub hub = hubs.save(Hub.create(form, chosen, adminId, now()));
        return HubDetail.of(hub, 0, 0, List.of());
    }

    @Transactional(readOnly = true)
    public HubDetail getHub(Long hubId) {
        Hub h = find(hubId);
        return HubDetail.of(h, orders.countActiveByHub(hubId), orders.countOpenByHub(hubId), List.of());
    }

    /** PC2. Lowering capacity to or below the active orders is allowed with a warning (A-16). */
    public HubDetail updateHub(Long hubId, HubForm form, Long adminId) {
        Hub h = find(hubId);
        List<String> errors = new ArrayList<>();
        if (form.getName() != null && hubs.existsByNameIgnoreCaseAndHubIdNot(form.getName().trim(), hubId)) {
            errors.add("A hub named \"" + form.getName().trim() + "\" already exists.");
        }
        List<Brand> chosen = form.getBrandIds().isEmpty() ? List.of() : brands.findAllActiveById(form.getBrandIds());
        errors.addAll(Hub.validate(form, chosen));
        if (!errors.isEmpty()) throw new BusinessRuleException(errors);
        h.updateSettings(form, chosen, adminId, now());
        int active = orders.countActiveByHub(hubId);
        List<String> warnings = new ArrayList<>();
        if (form.getMaxActiveOrders() <= active) {
            warnings.add("The hub has " + active + " active orders, so it is Busy until orders drain.");
        }
        hubs.save(h);
        return HubDetail.of(h, active, orders.countOpenByHub(hubId), warnings);
    }

    /** PC3: pause or resume. */
    public HubDetail setHubStatus(Long hubId, HubStatus status, Long adminId) {
        Hub h = find(hubId);
        if (status == HubStatus.Paused) h.pause(adminId, now());
        else if (status == HubStatus.Active) h.resume(adminId, now());
        else throw new BusinessRuleException("Use Archive to archive a hub.");
        hubs.save(h);
        return getHubAfter(h);
    }

    /** PC4, A-15: refused while the hub has open orders. */
    public HubDetail archiveHub(Long hubId, Long adminId) {
        Hub h = find(hubId);
        int open = orders.countOpenByHub(hubId);
        if (open > 0) {
            throw new BusinessRuleException(h.getName() + " still has " + open
                    + " open order(s). Pause the hub and archive it when they are closed.");
        }
        h.archive(adminId, now());
        hubs.save(h);
        return getHubAfter(h);
    }

    private HubDetail getHubAfter(Hub h) {
        return HubDetail.of(h, orders.countActiveByHub(h.getHubId()), orders.countOpenByHub(h.getHubId()), List.of());
    }

    private Hub find(Long hubId) {
        return hubs.findById(hubId).orElseThrow(() -> new BusinessRuleException("Unknown hub."));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
