package com.saigonbite.ofdh.config;

import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;

/**
 * Spring Security configuration: e-mail + BCrypt password sign-in, public storefront at /, strict URL role rules
 * (NFR2), CSRF protection on every form, and POST sign-out. Author: 523H0009.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {
    /** The default landing page of each role after sign-in. */
    public static final Map<String, String> HOME = Map.of(
            "Customer", "/customer/order",
            "Kitchen", "/kitchen",
            "Shipper", "/shipper",
            "Office", "/office",
            "Admin", "/admin/hubs",
            "Manager", "/manager/reports");

    public static Optional<String> homeOf(String role) {
        return Optional.ofNullable(HOME.get(role));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        HttpSessionRequestCache cache = new HttpSessionRequestCache();
        http.requestCache(rc -> rc.requestCache(cache))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/login", "/register", "/error", "/css/**", "/js/**", "/img/**", "/favicon.ico").permitAll()
                        .requestMatchers("/customer/**", "/api/customer/**").hasRole("CUSTOMER")
                        .requestMatchers("/kitchen/**", "/api/kitchen/**").hasRole("KITCHEN")
                        .requestMatchers("/shipper/**", "/api/shipper/**").hasRole("SHIPPER")
                        .requestMatchers("/office/**").hasRole("OFFICE")
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/manager/**").hasRole("MANAGER")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/signin")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler(roleHome(cache))
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(out -> out
                        .logoutUrl("/signout")
                        .logoutSuccessUrl("/?signedout")
                        .deleteCookies("JSESSIONID"))
                .exceptionHandling(ex -> ex.accessDeniedHandler((req, res, denied) ->
                        res.sendError(HttpServletResponse.SC_FORBIDDEN, "This page belongs to another role.")));
        return http.build();
    }

    /** After sign-in, honor safe Customer checkout redirect if present; otherwise land on the role's default home. */
    private static AuthenticationSuccessHandler roleHome(HttpSessionRequestCache cache) {
        return (req, res, auth) -> {
            String role = ((AccountPrincipal) auth.getPrincipal()).getCurrentUser().role();
            String next = req.getParameter("next");
            if ("Customer".equals(role) && next != null && next.startsWith("/customer/")) {
                res.sendRedirect(req.getContextPath() + next);
                return;
            }
            SavedRequest saved = cache.getRequest(req, res);
            if (saved != null && "Customer".equals(role) && saved.getRedirectUrl().contains("/customer/")) {
                cache.removeRequest(req, res);
                res.sendRedirect(saved.getRedirectUrl());
                return;
            }
            res.sendRedirect(req.getContextPath() + homeOf(role).orElse("/"));
        };
    }
}
