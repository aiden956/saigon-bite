package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.dataaccess.*;
import com.saigonbite.ofdh.domain.*;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Support flow S2: Admin CRUD for Brands, Menu Items (+ hub assignments), Vouchers, and Staff Accounts.
 * Author: 523H0009.
 */
@Service
public class CatalogAdminController {
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern CODE = Pattern.compile("^[A-Z0-9_-]{3,30}$");

    private final BrandRepository brands;
    private final MenuItemRepository items;
    private final HubRepository hubs;
    private final HubMenuItemRepository hubMenuItems;
    private final VoucherRepository vouchers;
    private final UserAccountRepository accounts;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public CatalogAdminController(BrandRepository brands, MenuItemRepository items, HubRepository hubs,
                                  HubMenuItemRepository hubMenuItems, VoucherRepository vouchers,
                                  UserAccountRepository accounts, PasswordEncoder encoder, Clock clock) {
        this.brands = brands;
        this.items = items;
        this.hubs = hubs;
        this.hubMenuItems = hubMenuItems;
        this.vouchers = vouchers;
        this.accounts = accounts;
        this.encoder = encoder;
        this.clock = clock;
    }

    /* ---------- Brands ---------- */

    @Transactional(readOnly = true)
    public List<Brand> listBrands() {
        return brands.findAllByOrderByName();
    }

    @Transactional
    public Brand createBrand(String name, String cuisine) {
        String cleanName = requireText(name, "Brand name", 80);
        String cleanCuisine = requireText(cuisine, "Cuisine", 40);
        if (brands.existsByNameIgnoreCase(cleanName)) {
            throw new BusinessRuleException("A brand named '" + cleanName + "' already exists.");
        }
        return brands.save(new Brand(cleanName, cleanCuisine));
    }

    @Transactional
    public Brand updateBrand(Long brandId, String name, String cuisine) {
        Brand b = brands.findById(brandId).orElseThrow(() -> new BusinessRuleException("Brand not found."));
        String cleanName = requireText(name, "Brand name", 80);
        String cleanCuisine = requireText(cuisine, "Cuisine", 40);
        if (brands.existsByNameIgnoreCaseAndBrandIdNot(cleanName, brandId)) {
            throw new BusinessRuleException("Another brand named '" + cleanName + "' already exists.");
        }
        b.update(cleanName, cleanCuisine);
        return brands.save(b);
    }

    @Transactional
    public void setBrandStatus(Long brandId, boolean active) {
        Brand b = brands.findById(brandId).orElseThrow(() -> new BusinessRuleException("Brand not found."));
        if (active) b.activate(); else b.archive();
        brands.save(b);
    }

    /* ---------- Menu Items ---------- */

    public record MenuItemRow(MenuItem item, Set<Long> hubIds) {}

    @Transactional(readOnly = true)
    public List<MenuItemRow> listMenuItems() {
        return items.findAllWithBrandOrderByBrandAndName().stream().map(i -> {
            Set<Long> assigned = new LinkedHashSet<>();
            hubMenuItems.findAllByItemId(i.getItemId()).stream()
                    .filter(HubMenuItem::isAvailable)
                    .forEach(hmi -> assigned.add(hmi.getHub().getHubId()));
            return new MenuItemRow(i, assigned);
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Hub> listHubs() {
        return hubs.findAllByOrderByName();
    }

    @Transactional
    public MenuItem createMenuItem(Long brandId, String nameVi, String nameEn, String description, long price,
                                   String imagePath, String tags, List<Long> hubIds) {
        Brand brand = brands.findById(brandId).orElseThrow(() -> new BusinessRuleException("Choose a valid brand."));
        String vi = requireText(nameVi, "Vietnamese name", 120);
        String en = requireText(nameEn, "English name", 120);
        if (price <= 0) throw new BusinessRuleException("Price must be a positive VND amount.");
        String img = sanitiseImagePath(imagePath);
        MenuItem saved = items.save(new MenuItem(brand, vi, en, trim(description), price, img, trim(tags)));
        syncHubAssignments(saved, hubIds);
        return saved;
    }

    @Transactional
    public MenuItem updateMenuItem(Long itemId, Long brandId, String nameVi, String nameEn, String description, long price,
                                   String imagePath, String tags, List<Long> hubIds) {
        MenuItem item = items.findById(itemId).orElseThrow(() -> new BusinessRuleException("Menu item not found."));
        Brand brand = brands.findById(brandId).orElseThrow(() -> new BusinessRuleException("Choose a valid brand."));
        String vi = requireText(nameVi, "Vietnamese name", 120);
        String en = requireText(nameEn, "English name", 120);
        if (price <= 0) throw new BusinessRuleException("Price must be a positive VND amount.");
        String img = sanitiseImagePath(imagePath);
        item.update(brand, vi, en, trim(description), price, img, trim(tags));
        items.save(item);
        syncHubAssignments(item, hubIds);
        return item;
    }

    @Transactional
    public void setMenuItemStatus(Long itemId, boolean active) {
        MenuItem item = items.findById(itemId).orElseThrow(() -> new BusinessRuleException("Menu item not found."));
        if (active) item.activate(); else item.archive();
        items.save(item);
    }

    private void syncHubAssignments(MenuItem item, List<Long> hubIds) {
        Set<Long> wanted = hubIds == null ? Set.of() : new HashSet<>(hubIds);
        LocalDateTime now = LocalDateTime.now(clock);
        Map<Long, HubMenuItem> existing = new HashMap<>();
        for (HubMenuItem hmi : hubMenuItems.findAllByItemId(item.getItemId())) {
            existing.put(hmi.getHub().getHubId(), hmi);
        }
        for (Hub h : hubs.findAllByOrderByName()) {
            boolean shouldServe = wanted.contains(h.getHubId());
            HubMenuItem current = existing.get(h.getHubId());
            if (current != null) {
                current.setAvailability(shouldServe, now);
                hubMenuItems.save(current);
            } else if (shouldServe) {
                hubMenuItems.save(new HubMenuItem(h, item, true, now));
            }
            if (shouldServe && !h.getBrands().contains(item.getBrand())) {
                h.getBrands().add(item.getBrand());
                hubs.save(h);
            }
        }
    }

    /* ---------- Vouchers ---------- */

    @Transactional(readOnly = true)
    public List<Voucher> listVouchers() {
        return vouchers.findAllByOrderByValidToDescCodeAsc();
    }

    @Transactional
    public Voucher createVoucher(String code, DiscountType type, long value, long maxDiscount, long minSubtotal,
                                 LocalDate validFrom, LocalDate validTo, int usageLimit) {
        String cleanCode = trim(code) == null ? null : trim(code).toUpperCase(Locale.ROOT);
        List<String> errors = validateVoucherFields(cleanCode, true, type, value, maxDiscount, minSubtotal, validFrom, validTo, usageLimit);
        if (!errors.isEmpty()) throw new BusinessRuleException(errors);
        if (vouchers.existsByCodeIgnoreCase(cleanCode)) {
            throw new BusinessRuleException("Voucher code '" + cleanCode + "' already exists.");
        }
        return vouchers.save(new Voucher(cleanCode, type, value, maxDiscount, minSubtotal, validFrom, validTo, usageLimit));
    }

    @Transactional
    public Voucher updateVoucher(Long voucherId, DiscountType type, long value, long maxDiscount, long minSubtotal,
                                 LocalDate validFrom, LocalDate validTo, int usageLimit) {
        Voucher v = vouchers.findById(voucherId).orElseThrow(() -> new BusinessRuleException("Voucher not found."));
        List<String> errors = validateVoucherFields(v.getCode(), false, type, value, maxDiscount, minSubtotal, validFrom, validTo, usageLimit);
        if (usageLimit < v.getUsedCount()) {
            errors.add("Usage limit cannot be less than current uses (" + v.getUsedCount() + ").");
        }
        if (!errors.isEmpty()) throw new BusinessRuleException(errors);
        v.update(type, value, maxDiscount, minSubtotal, validFrom, validTo, usageLimit);
        return vouchers.save(v);
    }

    @Transactional
    public void setVoucherStatus(Long voucherId, boolean active) {
        Voucher v = vouchers.findById(voucherId).orElseThrow(() -> new BusinessRuleException("Voucher not found."));
        if (active) v.activate(); else v.archive();
        vouchers.save(v);
    }

    private List<String> validateVoucherFields(String code, boolean checkCode, DiscountType type, long value,
                                               long maxDiscount, long minSubtotal, LocalDate from, LocalDate to, int limit) {
        List<String> e = new ArrayList<>();
        if (checkCode && (code == null || !CODE.matcher(code).matches())) {
            e.add("Voucher code must be 3 to 30 letters, digits, hyphens, or underscores.");
        }
        if (type == null) e.add("Choose Percent or Fixed discount.");
        if (value <= 0) e.add("Discount value must be positive.");
        if (type == DiscountType.Percent && value > 90) e.add("Percent discount cannot exceed 90%.");
        if (maxDiscount <= 0) e.add("Max discount must be positive.");
        if (minSubtotal < 0) e.add("Minimum subtotal cannot be negative.");
        if (from == null || to == null) e.add("Valid from and valid to dates are required.");
        else if (to.isBefore(from)) e.add("Valid to date must be on or after valid from date.");
        if (limit <= 0) e.add("Usage limit must be at least 1.");
        return e;
    }

    /* ---------- Staff Accounts ---------- */

    public record StaffRow(Long accountId, String fullName, String email, StaffRole role,
                           RecordStatus status, Long hubId, String hubName, String vehiclePlate) {}

    @Transactional(readOnly = true)
    public List<StaffRow> listStaff() {
        return accounts.findAllByOrderByAccountId().stream()
                .filter(u -> u instanceof StaffMember)
                .map(u -> {
                    StaffMember sm = (StaffMember) u;
                    Long hubId = null;
                    String hubName = null;
                    String plate = null;
                    if (sm instanceof KitchenStaff ks && ks.getHub() != null) {
                        hubId = ks.getHub().getHubId();
                        hubName = ks.getHub().getName();
                    } else if (sm instanceof Shipper sh) {
                        plate = sh.getVehiclePlate();
                    }
                    return new StaffRow(sm.getAccountId(), sm.getFullName(), sm.getEmail(), sm.getStaffRole(),
                            sm.getStatus(), hubId, hubName, plate);
                }).toList();
    }

    @Transactional
    public StaffMember createStaff(StaffRole role, String fullName, String email, String password,
                                   Long hubId, String vehiclePlate) {
        List<String> errors = new ArrayList<>();
        String cleanName = trim(fullName);
        String cleanEmail = trim(email) == null ? null : trim(email).toLowerCase(Locale.ROOT);
        if (role == null) errors.add("Choose a staff role.");
        if (cleanName == null) errors.add("Full name is required.");
        else if (cleanName.length() > 100) errors.add("Full name is at most 100 characters.");
        if (cleanEmail == null || cleanEmail.length() > 120 || !EMAIL.matcher(cleanEmail).matches()) {
            errors.add("Enter a valid e-mail address.");
        }
        String pw = password == null ? "" : password;
        if (pw.length() < 8 || pw.length() > 64 || !pw.matches(".*[A-Za-z].*") || !pw.matches(".*\\d.*")) {
            errors.add("Password must be 8 to 64 characters with at least one letter and one digit.");
        }
        Hub hub = null;
        if (role == StaffRole.Kitchen) {
            hub = hubId == null ? null : hubs.findById(hubId).orElse(null);
            if (hub == null) errors.add("Kitchen staff must be assigned to a hub.");
        }
        String cleanPlate = trim(vehiclePlate);
        if (role == StaffRole.Shipper && cleanPlate == null) {
            errors.add("Shipper accounts require a vehicle plate.");
        }
        if (!errors.isEmpty()) throw new BusinessRuleException(errors);
        if (accounts.existsByEmailIgnoreCase(cleanEmail)) {
            throw new BusinessRuleException("E-mail '" + cleanEmail + "' is already registered.");
        }

        String hash = encoder.encode(pw);
        StaffMember staff = switch (role) {
            case Kitchen -> new KitchenStaff(cleanName, cleanEmail, hash, hub);
            case Shipper -> new Shipper(cleanName, cleanEmail, hash, cleanPlate);
            case Admin, Manager, Office -> new StaffMember(cleanName, cleanEmail, hash, role);
        };
        return accounts.save(staff);
    }

    @Transactional
    public StaffMember updateStaff(Long accountId, String fullName, Long hubId, String vehiclePlate) {
        UserAccount u = accounts.findById(accountId).orElseThrow(() -> new BusinessRuleException("Staff account not found."));
        if (!(u instanceof StaffMember sm)) throw new BusinessRuleException("Not a staff account.");
        String cleanName = requireText(fullName, "Full name", 100);
        sm.updateName(cleanName);
        if (sm instanceof KitchenStaff ks) {
            Hub hub = hubId == null ? null : hubs.findById(hubId).orElse(null);
            if (hub == null) throw new BusinessRuleException("Kitchen staff must be assigned to a hub.");
            ks.assignHub(hub);
        } else if (sm instanceof Shipper sh) {
            sh.updateVehiclePlate(requireText(vehiclePlate, "Vehicle plate", 30));
        }
        return accounts.save(sm);
    }

    @Transactional
    public void setStaffStatus(Long accountId, boolean active, Long actingAdminId) {
        UserAccount u = accounts.findById(accountId).orElseThrow(() -> new BusinessRuleException("Staff account not found."));
        if (!(u instanceof StaffMember sm)) throw new BusinessRuleException("Not a staff account.");
        if (!active && sm.getAccountId().equals(actingAdminId)) {
            throw new BusinessRuleException("You cannot archive your own admin account while signed in.");
        }
        if (active) sm.activate(); else sm.archive();
        accounts.save(sm);
    }

    public List<String> availableDishImages() {
        List<String> list = new ArrayList<>();
        for (int i = 1; i <= 28; i++) {
            list.add(String.format("/img/dishes/dish-%02d.jpg", i));
        }
        return list;
    }

    private static String sanitiseImagePath(String raw) {
        String s = trim(raw);
        if (s == null || !s.startsWith("/img/")) return "/img/dishes/dish-01.jpg";
        return s.length() > 200 ? "/img/dishes/dish-01.jpg" : s;
    }

    private static String requireText(String raw, String label, int maxLen) {
        String s = trim(raw);
        if (s == null) throw new BusinessRuleException(label + " is required.");
        if (s.length() > maxLen) throw new BusinessRuleException(label + " is at most " + maxLen + " characters.");
        return s;
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
