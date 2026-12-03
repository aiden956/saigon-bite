package com.saigonbite.ofdh.controller;

import com.saigonbite.ofdh.domain.AddressType;
import com.saigonbite.ofdh.domain.CustomerType;

/**
 * What a new customer types on the registration page (S2, US-11). A Local customer gives a Vietnamese mobile number;
 * a Tourist gives a passport number and nationality. The first delivery address is part of the same form.
 * toString never prints the password or the passport number (NFR3). Author: 523H0009 (Le Duy Hai Dang).
 */
public class RegistrationForm {
    private CustomerType customerType = CustomerType.Local;
    private String fullName;
    private String email;
    private String password;
    private String confirmPassword;
    private String vietnameseMobile;
    private String passportNumber;
    private String nationality;
    private String addressLabel;
    private String addressText;
    private String district;
    private AddressType addressType = AddressType.Home;
    private String hotelName;

    public CustomerType getCustomerType() { return customerType; }
    public void setCustomerType(CustomerType customerType) { this.customerType = customerType; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }
    public String getVietnameseMobile() { return vietnameseMobile; }
    public void setVietnameseMobile(String vietnameseMobile) { this.vietnameseMobile = vietnameseMobile; }
    public String getPassportNumber() { return passportNumber; }
    public void setPassportNumber(String passportNumber) { this.passportNumber = passportNumber; }
    public String getNationality() { return nationality; }
    public void setNationality(String nationality) { this.nationality = nationality; }
    public String getAddressLabel() { return addressLabel; }
    public void setAddressLabel(String addressLabel) { this.addressLabel = addressLabel; }
    public String getAddressText() { return addressText; }
    public void setAddressText(String addressText) { this.addressText = addressText; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public AddressType getAddressType() { return addressType; }
    public void setAddressType(AddressType addressType) { this.addressType = addressType; }
    public String getHotelName() { return hotelName; }
    public void setHotelName(String hotelName) { this.hotelName = hotelName; }

    /** The form goes back to the page after an error without the passwords (they are typed again). */
    public void clearPasswords() {
        password = null;
        confirmPassword = null;
    }

    @Override
    public String toString() {
        return "RegistrationForm[" + customerType + ", " + email + "]";
    }
}
