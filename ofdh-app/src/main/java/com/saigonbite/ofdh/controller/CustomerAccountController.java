package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.dataaccess.DeliveryAddressRepository;
import com.saigonbite.ofdh.dataaccess.DistanceProvider;
import com.saigonbite.ofdh.dataaccess.UserAccountRepository;
import com.saigonbite.ofdh.domain.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Support flow S2: customer profile editing and saved delivery address CRUD. Author: 523H0009.
 */
@Service
public class CustomerAccountController {
    private static final Pattern VN_MOBILE = Pattern.compile("^0(3|5|7|8|9)\\d{8}$");

    private final UserAccountRepository accounts;
    private final DeliveryAddressRepository addresses;
    private final DistanceProvider distances;

    public CustomerAccountController(UserAccountRepository accounts, DeliveryAddressRepository addresses,
                                     DistanceProvider distances) {
        this.accounts = accounts;
        this.addresses = addresses;
        this.distances = distances;
    }

    public record ProfileView(Long accountId, String fullName, String email, CustomerType customerType,
                              String vietnameseMobile, String nationality, List<DeliveryAddress> addresses) {}

    public record AddressForm(String label, String addressText, String district, AddressType addressType, String hotelName) {}

    public List<String> districts() {
        return distances.coveredDistricts();
    }

    @Transactional(readOnly = true)
    public ProfileView getProfile(Long customerId) {
        Customer c = requireCustomer(customerId);
        String mobile = c instanceof LocalCustomer lc ? lc.getVietnameseMobile() : null;
        String nationality = c instanceof TouristCustomer tc ? tc.getNationality() : null;
        return new ProfileView(c.getAccountId(), c.getFullName(), c.getEmail(), c.getCustomerType(),
                mobile, nationality, addresses.findActiveByCustomer(customerId));
    }

    @Transactional
    public void updateProfile(Long customerId, String fullName, String vietnameseMobile, String nationality) {
        Customer c = requireCustomer(customerId);
        List<String> errors = new ArrayList<>();
        String cleanName = trim(fullName);
        if (cleanName == null) errors.add("Full name is required.");
        else if (cleanName.length() > 100) errors.add("Full name is at most 100 characters.");

        if (c instanceof LocalCustomer lc) {
            String mobile = RegistrationController.normaliseMobile(vietnameseMobile);
            if (mobile == null) errors.add("A local customer needs a Vietnamese mobile number.");
            else if (!VN_MOBILE.matcher(mobile).matches()) errors.add("Enter a Vietnamese mobile number such as 0901234567.");
            if (!errors.isEmpty()) throw new BusinessRuleException(errors);
            lc.updateName(cleanName);
            lc.updateMobile(mobile);
        } else if (c instanceof TouristCustomer tc) {
            String cleanNat = trim(nationality);
            if (cleanNat == null) errors.add("Nationality is required.");
            else if (cleanNat.length() > 40) errors.add("Nationality is at most 40 characters.");
            if (!errors.isEmpty()) throw new BusinessRuleException(errors);
            tc.updateName(cleanName);
            tc.updateNationality(cleanNat);
        }
        accounts.save(c);
    }

    @Transactional
    public DeliveryAddress addAddress(Long customerId, AddressForm f) {
        Customer c = requireCustomer(customerId);
        ValidatedAddress v = validateAddress(f);
        DeliveryAddress saved = addresses.save(new DeliveryAddress(c, v.label, v.addressText, v.district, v.type, v.hotelName));
        if (!distances.registerAddress(saved.getAddressId(), saved.getDistrict())) {
            throw new BusinessRuleException("We do not deliver to " + saved.getDistrict() + " yet.");
        }
        return saved;
    }

    @Transactional
    public DeliveryAddress updateAddress(Long customerId, Long addressId, AddressForm f) {
        DeliveryAddress a = requireOwnedAddress(customerId, addressId);
        ValidatedAddress v = validateAddress(f);
        a.update(v.label, v.addressText, v.district, v.type, v.hotelName);
        addresses.save(a);
        if (!distances.registerAddress(a.getAddressId(), a.getDistrict())) {
            throw new BusinessRuleException("We do not deliver to " + a.getDistrict() + " yet.");
        }
        return a;
    }

    @Transactional
    public void archiveAddress(Long customerId, Long addressId) {
        DeliveryAddress a = requireOwnedAddress(customerId, addressId);
        List<DeliveryAddress> active = addresses.findActiveByCustomer(customerId);
        if (active.size() <= 1) {
            throw new BusinessRuleException("Keep at least one active delivery address on your account.");
        }
        a.archive();
        addresses.save(a);
    }

    private Customer requireCustomer(Long customerId) {
        UserAccount u = accounts.findById(customerId).orElseThrow(() -> new BusinessRuleException("Account not found."));
        if (!(u instanceof Customer c)) {
            throw new BusinessRuleException("Customer account required.");
        }
        return c;
    }

    private DeliveryAddress requireOwnedAddress(Long customerId, Long addressId) {
        DeliveryAddress a = addresses.findById(addressId)
                .filter(x -> x.getCustomer().getAccountId().equals(customerId) && x.getStatus() == RecordStatus.Active)
                .orElseThrow(() -> new BusinessRuleException("Saved address not found."));
        return a;
    }

    private record ValidatedAddress(String label, String addressText, String district, AddressType type, String hotelName) {}

    private ValidatedAddress validateAddress(AddressForm f) {
        List<String> errors = new ArrayList<>();
        AddressType type = f.addressType() == null ? AddressType.Home : f.addressType();
        String label = trim(f.label()) == null ? type.name() : trim(f.label());
        String text = trim(f.addressText());
        String district = trim(f.district());
        String hotel = type == AddressType.Hotel ? trim(f.hotelName()) : null;

        if (label.length() > 40) errors.add("Address label is at most 40 characters.");
        if (text == null) errors.add("Street address is required.");
        else if (text.length() > 200) errors.add("Street address is at most 200 characters.");
        if (district == null || !districts().contains(district)) errors.add("Choose one of the districts we deliver to.");
        if (type == AddressType.Hotel && hotel == null) errors.add("Give the hotel name for a hotel address.");
        if (hotel != null && hotel.length() > 100) errors.add("Hotel name is at most 100 characters.");
        if (!errors.isEmpty()) throw new BusinessRuleException(errors);
        return new ValidatedAddress(label, text, district, type, hotel);
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
