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

/**
 * Sign-in with e-mail and password (Sprint 3, T034). Passwords are checked against BCrypt hashes; every role
 * restriction is enforced here by URL prefix (NFR2): not signed in goes to the sign-in page, a signed-in user of
 * another role gets 403. CSRF protection is on for every form; sign-out is a POST. Author: 523H0009.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {
    /** The first page of each role after sign-in. */
    public static final Map<String, String> HOME = Map.of("Customer", "/customer/order", "Kitchen", "/kitchen",
            "Shipper", "/shipper", "Admin", "/admin/hubs", "Manager", "/manager/reports");

    public static Optional<String> homeOf(String role) {
        return Optional.ofNullable(HOME.get(role));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/register", "/error", "/css/**", "/js/**", "/img/**", "/favicon.ico").permitAll()
                        .requestMatchers("/customer/**").hasRole("CUSTOMER")
                        .requestMatchers("/kitchen/**").hasRole("KITCHEN")
                        .requestMatchers("/shipper/**").hasRole("SHIPPER")
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/manager/**").hasRole("MANAGER")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/")
                        .loginProcessingUrl("/signin")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler(roleHome())
                        .failureUrl("/?error")
                        .permitAll())
                .logout(out -> out
                        .logoutUrl("/signout")
                        .logoutSuccessUrl("/?signedout")
                        .deleteCookies("JSESSIONID"))
                .exceptionHandling(ex -> ex.accessDeniedHandler((req, res, denied) ->
                        res.sendError(HttpServletResponse.SC_FORBIDDEN, "This page belongs to another role.")));
        return http.build();
    }

    /** After sign-in every role lands on its own first page; a role without pages stays on the sign-in page. */
    private static AuthenticationSuccessHandler roleHome() {
        return (req, res, auth) -> {
            String role = ((AccountPrincipal) auth.getPrincipal()).getCurrentUser().role();
            res.sendRedirect(req.getContextPath() + homeOf(role).orElse("/"));
        };
    }
}
