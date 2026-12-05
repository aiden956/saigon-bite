package com.saigonbite.ofdh;

import static com.saigonbite.ofdh.TestAuth.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.saigonbite.ofdh.config.AccountPrincipal;
import com.saigonbite.ofdh.controller.PlaceOrderController;
import com.saigonbite.ofdh.controller.RegistrationController;
import com.saigonbite.ofdh.controller.RegistrationForm;
import com.saigonbite.ofdh.dataaccess.DeliveryAddressRepository;
import com.saigonbite.ofdh.dataaccess.UserAccountRepository;
import com.saigonbite.ofdh.domain.*;
import com.saigonbite.ofdh.view.CurrentUser;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/**
 * Sprint 3, T034 and S2 (US-11): password sign-in with BCrypt, role rules (NFR2), CSRF, sign-out, and customer
 * registration for Local and Tourist customers. Author: 523H0009 (Le Duy Hai Dang).
 */
@SpringBootTest
class AuthAndRegistrationTests {
    static final String DEMO_PASSWORD = "SaigonBite123!";
    @Autowired WebApplicationContext wac;
    @Autowired UserAccountRepository accounts;
    @Autowired DeliveryAddressRepository addresses;
    @Autowired RegistrationController registration;
    @Autowired PlaceOrderController placeOrder;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate jdbc;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(springSecurity()).build();
    }

    static String newEmail(String who) {
        return who + "." + Fixtures.key().substring(0, 8) + "@example.test";
    }

    static RegistrationForm local(String email) {
        RegistrationForm f = new RegistrationForm();
        f.setCustomerType(CustomerType.Local);
        f.setFullName("Le Thi Lan");
        f.setEmail(email);
        f.setPassword("Lan2026pass");
        f.setConfirmPassword("Lan2026pass");
        f.setVietnameseMobile("090 765 4321");
        f.setAddressType(AddressType.Home);
        f.setAddressText("8 Pasteur, Ben Nghe");
        f.setDistrict("District 1");
        return f;
    }

    static RegistrationForm tourist(String email) {
        RegistrationForm f = new RegistrationForm();
        f.setCustomerType(CustomerType.Tourist);
        f.setFullName("Lukas Becker");
        f.setEmail(email);
        f.setPassword("Saigon2026trip");
        f.setConfirmPassword("Saigon2026trip");
        f.setPassportNumber("c01x00t47");
        f.setNationality("Germany");
        f.setAddressType(AddressType.Hotel);
        f.setHotelName("Caravelle Hotel");
        f.setAddressText("19 Lam Son Square, Ben Nghe");
        f.setDistrict("District 1");
        return f;
    }

    @Test
    @DisplayName("T034: the right e-mail and password sign in and land on the role's first page")
    void signInWithPassword() throws Exception {
        mvc.perform(formLogin("/signin").userParameter("email").user("admin@saigonbite.test").password(DEMO_PASSWORD))
                .andExpect(authenticated().withRoles("ADMIN")).andExpect(redirectedUrl("/admin/hubs"));
        mvc.perform(formLogin("/signin").userParameter("email").user("KITCHEN.Q1@saigonbite.test").password(DEMO_PASSWORD))
                .andExpect(authenticated().withRoles("KITCHEN")).andExpect(redirectedUrl("/kitchen"));
    }

    @Test
    @DisplayName("T034: a wrong password or an unknown e-mail is refused with one general message")
    void wrongPasswordRefused() throws Exception {
        mvc.perform(formLogin("/signin").userParameter("email").user("manager@saigonbite.test").password("wrong-password1"))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
        mvc.perform(formLogin("/signin").userParameter("email").user("nobody@saigonbite.test").password(DEMO_PASSWORD))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
        mvc.perform(get("/login").param("error", "")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("The e-mail or password is wrong")));
    }

    @Test
    @DisplayName("NFR3: every stored password is a BCrypt hash that matches the demo password, never plain text")
    void passwordsStoredAsBCrypt() {
        List<String> hashes = jdbc.queryForList("SELECT password_hash FROM user_account", String.class);
        assertThat(hashes).isNotEmpty().allSatisfy(h -> {
            assertThat(h).startsWith("$2a$10$").hasSize(60).doesNotContain(DEMO_PASSWORD);
        });
        assertThat(encoder.matches(DEMO_PASSWORD, accounts.findByEmailIgnoreCase("minhanh@example.test").orElseThrow().getPasswordHash())).isTrue();
        assertThatThrownBy(() -> new LocalCustomer("X", "x@example.test", "plain-text", "0901234567"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("NFR2: another role's page gives 403, no sign-in goes to the sign-in page, and POST needs a CSRF token")
    void rolesAndCsrf() throws Exception {
        mvc.perform(get("/admin/hubs").with(as(4, "Kitchen", 1L))).andExpect(status().isForbidden());
        mvc.perform(get("/kitchen").with(as(9, "Customer", null))).andExpect(status().isForbidden());
        mvc.perform(get("/customer/order").with(as(2, "Manager", null))).andExpect(status().isForbidden());
        mvc.perform(get("/manager/reports")).andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Location", org.hamcrest.Matchers.endsWith("/login")));
        mvc.perform(post("/signin").param("email", "admin@saigonbite.test").param("password", DEMO_PASSWORD))
                .andExpect(status().isForbidden()); // no CSRF token
        mvc.perform(post("/kitchen/orders/1/accept").with(as(4, "Kitchen", 1L))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sign-out is a POST and ends the session")
    void signOut() throws Exception {
        mvc.perform(post("/signout").with(as(9, "Customer", null)).with(csrf()))
                .andExpect(redirectedUrl("/?signedout")).andExpect(unauthenticated());
    }

    @Test
    @DisplayName("S2: a Local customer registers, signs in with the new password and can order at once (UC1)")
    void registerLocal() throws Exception {
        String email = newEmail("lan");
        RegistrationForm f = local(email);
        mvc.perform(post("/register").with(csrf())
                        .param("customerType", "Local").param("fullName", f.getFullName()).param("email", email.toUpperCase())
                        .param("password", f.getPassword()).param("confirmPassword", f.getConfirmPassword())
                        .param("vietnameseMobile", f.getVietnameseMobile()).param("addressType", "Home")
                        .param("addressLabel", "").param("addressText", f.getAddressText()).param("district", f.getDistrict()))
                .andExpect(redirectedUrl("/login")).andExpect(flash().attribute("registeredEmail", email));

        LocalCustomer c = (LocalCustomer) accounts.findByEmailIgnoreCase(email).orElseThrow();
        assertThat(c.getVietnameseMobile()).isEqualTo("0907654321");
        assertThat(c.getPasswordHash()).startsWith("$2a$").isNotEqualTo(f.getPassword());
        assertThat(encoder.matches(f.getPassword(), c.getPasswordHash())).isTrue();
        Long addressId = addresses.findActiveByCustomer(c.getAccountId()).get(0).getAddressId();
        assertThat(placeOrder.listEligibleHubs(addressId)).isNotEmpty();
        assertThat(placeOrder.paymentMethodsFor(c.getAccountId(), addressId)).containsExactly(PaymentMethod.Cash, PaymentMethod.Wallet);

        mvc.perform(formLogin("/signin").userParameter("email").user(email).password(f.getPassword()))
                .andExpect(authenticated().withRoles("CUSTOMER")).andExpect(redirectedUrl("/customer/order"));
    }

    @Test
    @DisplayName("S2: a Tourist registers with passport, nationality and a hotel address and may pay by card")
    @Transactional
    void registerTourist() {
        String email = newEmail("lukas");
        RegistrationController.Registered r = registration.registerCustomer(tourist(email));
        TouristCustomer t = (TouristCustomer) accounts.findById(r.accountId()).orElseThrow();
        assertThat(t.getNationality()).isEqualTo("Germany");
        assertThat(jdbc.queryForObject("SELECT passport_number FROM user_account WHERE account_id = ?", String.class, r.accountId()))
                .isEqualTo("C01X00T47");
        DeliveryAddress a = addresses.findActiveByCustomer(r.accountId()).get(0);
        assertThat(a.getAddressType()).isEqualTo(AddressType.Hotel);
        assertThat(a.snapshot()).contains("Caravelle Hotel");
        assertThat(t.mayPayWith(PaymentMethod.Card)).isTrue();
        assertThat(t.mayPayWith(PaymentMethod.Wallet)).isFalse();
    }

    @Test
    @DisplayName("S2: a used e-mail (any letter case) is refused and nothing is saved")
    void duplicateEmailRefused() throws Exception {
        long before = accounts.count();
        assertThatThrownBy(() -> registration.registerCustomer(local("MinhAnh@Example.test")))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("already registered");
        mvc.perform(post("/register").with(csrf()).param("customerType", "Tourist").param("fullName", "Emma Copy")
                        .param("email", "emma.wilson@example.test").param("password", "Another2026").param("confirmPassword", "Another2026")
                        .param("passportNumber", "P7654321").param("nationality", "Ireland").param("addressType", "Home")
                        .param("addressText", "1 Dong Khoi").param("district", "District 1"))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("already registered")));
        assertThat(accounts.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("S2: missing type-specific fields, a weak or mismatched password and an unknown district are all listed")
    void missingFieldsRefused() {
        RegistrationForm noMobile = local(newEmail("nomobile"));
        noMobile.setVietnameseMobile(" ");
        noMobile.setPassword("short1");
        noMobile.setConfirmPassword("short2");
        assertThatThrownBy(() -> registration.registerCustomer(noMobile)).isInstanceOfSatisfying(BusinessRuleException.class, e ->
                assertThat(e.getReasons()).contains("A local customer needs a Vietnamese mobile number.",
                        "Password must be 8 to 64 characters.", "The two passwords do not match."));

        RegistrationForm noPassport = tourist(newEmail("nopassport"));
        noPassport.setPassportNumber(null);
        noPassport.setNationality("");
        noPassport.setHotelName(null);
        noPassport.setDistrict("District 9");
        assertThatThrownBy(() -> registration.registerCustomer(noPassport)).isInstanceOfSatisfying(BusinessRuleException.class, e ->
                assertThat(e.getReasons()).contains("A tourist needs a passport number.", "A tourist needs a nationality.",
                        "Give the hotel name for a hotel address.", "Choose one of the districts we deliver to."));

        RegistrationForm badMobile = local(newEmail("badmobile"));
        badMobile.setVietnameseMobile("12345");
        badMobile.setPassword("onlyletters");
        badMobile.setConfirmPassword("onlyletters");
        assertThatThrownBy(() -> registration.registerCustomer(badMobile)).isInstanceOfSatisfying(BusinessRuleException.class, e ->
                assertThat(e.getReasons()).contains("Enter a Vietnamese mobile number such as 0901234567.",
                        "Password must contain at least one letter and one digit."));
    }

    @Test
    @DisplayName("A-10: an archived account cannot sign in, even with the right password")
    void archivedAccountRefused() throws Exception {
        String email = newEmail("closed");
        RegistrationController.Registered r = registration.registerCustomer(local(email));
        jdbc.update("UPDATE user_account SET status = 'Archived' WHERE account_id = ?", r.accountId());
        mvc.perform(formLogin("/signin").userParameter("email").user(email).password("Lan2026pass"))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @DisplayName("NFR3: passwords and passport numbers never appear in toString (and so never in a log line)")
    void secretsNotPrinted() {
        RegistrationForm f = tourist("lukas@example.test");
        assertThat(f.toString()).doesNotContain("Saigon2026trip").doesNotContain("c01x00t47");
        AccountPrincipal p = new AccountPrincipal(new CurrentUser(1L, "A", "Admin", null), "a@x.test", "$2a$10$secret", true);
        assertThat(p.toString()).doesNotContain("$2a$");
        assertThat(accounts.findById(1L).orElseThrow().toString()).doesNotContain("$2a$");
    }
}
