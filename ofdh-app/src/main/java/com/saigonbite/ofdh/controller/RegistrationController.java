package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.dataaccess.DeliveryAddressRepository;
import com.saigonbite.ofdh.dataaccess.DistanceProvider;
import com.saigonbite.ofdh.dataaccess.UserAccountRepository;
import com.saigonbite.ofdh.domain.AddressType;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import com.saigonbite.ofdh.domain.Customer;
import com.saigonbite.ofdh.domain.CustomerType;
import com.saigonbite.ofdh.domain.DeliveryAddress;
import com.saigonbite.ofdh.domain.LocalCustomer;
import com.saigonbite.ofdh.domain.TouristCustomer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Use case controller of support flow S2, customer registration (US-11). It checks the form, hashes the password with
 * BCrypt, and saves the customer with the first delivery address in one transaction, so a new customer can order at
 * once (UC1). The e-mail is unique: checked first and kept by the UNIQUE constraint. Author: 523H0009.
 */
@Service
public class RegistrationController {
    public static final int MIN_PASSWORD = 8;
    public static final int MAX_PASSWORD = 64;
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern VN_MOBILE = Pattern.compile("^0(3|5|7|8|9)\\d{8}$");
    private static final Pattern PASSPORT = Pattern.compile("^[A-Z0-9]{6,20}$");

    private final UserAccountRepository accounts;
    private final DeliveryAddressRepository addresses;
    private final DistanceProvider distances;
    private final PasswordEncoder encoder;
    private final TransactionTemplate tx;

    public RegistrationController(UserAccountRepository accounts, DeliveryAddressRepository addresses, DistanceProvider distances,
                                  PasswordEncoder encoder, PlatformTransactionManager txm) {
        this.accounts = accounts;
        this.addresses = addresses;
        this.distances = distances;
        this.encoder = encoder;
        this.tx = new TransactionTemplate(txm);
    }

    /** Districts a new address can be in (those with known distances). */
    public List<String> districts() {
        return distances.coveredDistricts();
    }

    /** Result of registerCustomer: the new account, to sign in with the given e-mail. */
    public record Registered(Long accountId, String email, CustomerType type) {}

    /** registerCustomer: nothing is saved when any rule fails; every failed rule is listed. */
    public Registered registerCustomer(RegistrationForm f) {
        String email = trim(f.getEmail()) == null ? null : trim(f.getEmail()).toLowerCase(Locale.ROOT);
        String mobile = normaliseMobile(f.getVietnameseMobile());
        String passport = trim(f.getPassportNumber()) == null ? null : trim(f.getPassportNumber()).toUpperCase(Locale.ROOT);
        List<String> reasons = validate(f, email, mobile, passport);
        if (!reasons.isEmpty()) {
            throw new BusinessRuleException(reasons);
        }
        try {
            return tx.execute(s -> {
                if (accounts.existsByEmailIgnoreCase(email)) {
                    throw new BusinessRuleException("This e-mail is already registered. Sign in instead.");
                }
                String hash = encoder.encode(f.getPassword());
                Customer c = f.getCustomerType() == CustomerType.Tourist
                        ? new TouristCustomer(trim(f.getFullName()), email, hash, passport, trim(f.getNationality()))
                        : new LocalCustomer(trim(f.getFullName()), email, hash, mobile);
                c = accounts.save(c);
                AddressType type = f.getAddressType() == null ? AddressType.Home : f.getAddressType();
                DeliveryAddress a = addresses.save(new DeliveryAddress(c, label(f), trim(f.getAddressText()), trim(f.getDistrict()), type,
                        type == AddressType.Hotel ? trim(f.getHotelName()) : null));
                if (!distances.registerAddress(a.getAddressId(), a.getDistrict())) {
                    throw new BusinessRuleException("We do not deliver to " + a.getDistrict() + " yet.");
                }
                return new Registered(c.getAccountId(), email, c.getCustomerType());
            });
        } catch (DataIntegrityViolationException e) {
            throw new BusinessRuleException("This e-mail is already registered. Sign in instead.");
        }
    }

    private List<String> validate(RegistrationForm f, String email, String mobile, String passport) {
        List<String> r = new ArrayList<>();
        if (f.getCustomerType() == null) r.add("Choose Local or Tourist.");
        if (blank(f.getFullName())) r.add("Full name is required.");
        else if (trim(f.getFullName()).length() > 100) r.add("Full name is at most 100 characters.");
        if (email == null) r.add("E-mail is required.");
        else if (email.length() > 120 || !EMAIL.matcher(email).matches()) r.add("Enter a valid e-mail address.");
        String pw = f.getPassword() == null ? "" : f.getPassword();
        if (pw.length() < MIN_PASSWORD || pw.length() > MAX_PASSWORD) {
            r.add("Password must be " + MIN_PASSWORD + " to " + MAX_PASSWORD + " characters.");
        } else if (!pw.matches(".*[A-Za-z].*") || !pw.matches(".*\\d.*")) {
            r.add("Password must contain at least one letter and one digit.");
        }
        if (!pw.equals(f.getConfirmPassword() == null ? "" : f.getConfirmPassword())) r.add("The two passwords do not match.");
        if (f.getCustomerType() == CustomerType.Local) {
            if (mobile == null) r.add("A local customer needs a Vietnamese mobile number.");
            else if (!VN_MOBILE.matcher(mobile).matches()) r.add("Enter a Vietnamese mobile number such as 0901234567.");
        }
        if (f.getCustomerType() == CustomerType.Tourist) {
            if (passport == null) r.add("A tourist needs a passport number.");
            else if (!PASSPORT.matcher(passport).matches()) r.add("A passport number is 6 to 20 letters and digits.");
            if (blank(f.getNationality())) r.add("A tourist needs a nationality.");
            else if (trim(f.getNationality()).length() > 40) r.add("Nationality is at most 40 characters.");
        }
        if (blank(f.getAddressText())) r.add("Delivery address is required.");
        else if (trim(f.getAddressText()).length() > 200) r.add("Delivery address is at most 200 characters.");
        if (blank(f.getDistrict()) || !districts().contains(trim(f.getDistrict()))) r.add("Choose one of the districts we deliver to.");
        if (f.getAddressType() == AddressType.Hotel && blank(f.getHotelName())) r.add("Give the hotel name for a hotel address.");
        if (label(f).length() > 40) r.add("Address name is at most 40 characters.");
        return r;
    }

    private static String label(RegistrationForm f) {
        return blank(f.getAddressLabel()) ? (f.getAddressType() == null ? "Home" : f.getAddressType().name()) : trim(f.getAddressLabel());
    }

    /** Accepts spaces, dots and +84; stores the 10-digit form 0xxxxxxxxx. */
    static String normaliseMobile(String raw) {
        if (blank(raw)) return null;
        String d = raw.replaceAll("[\\s.\\-()]", "");
        if (d.startsWith("+84")) d = "0" + d.substring(3);
        else if (d.startsWith("84") && d.length() == 11) d = "0" + d.substring(2);
        return d;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String trim(String s) {
        return blank(s) ? null : s.trim();
    }
}
