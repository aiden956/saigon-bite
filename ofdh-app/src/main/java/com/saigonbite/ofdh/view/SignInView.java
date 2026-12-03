package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.config.SecurityConfig;
import com.saigonbite.ofdh.config.WebConfig;
import com.saigonbite.ofdh.dataaccess.UserAccountRepository;
import com.saigonbite.ofdh.domain.UserAccount;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The sign-in page (T034). The form posts e-mail and password to /signin, which Spring Security checks against the
 * BCrypt hash. For the classroom demo the page can also list the seeded accounts (ofdh.auth.show-demo-accounts):
 * choosing one only fills the form, it still signs in through the same password check. Author: 523H0009.
 */
@Controller
public class SignInView {
    private static final List<String> ROLES = List.of("Customer", "Kitchen", "Shipper", "Admin", "Manager");
    private final UserAccountRepository accounts;
    private final boolean showDemoAccounts;
    private final String demoPassword;

    public SignInView(UserAccountRepository accounts, @Value("${ofdh.auth.show-demo-accounts:false}") boolean showDemoAccounts,
                      @Value("${ofdh.auth.demo-password:}") String demoPassword) {
        this.accounts = accounts;
        this.showDemoAccounts = showDemoAccounts;
        this.demoPassword = demoPassword;
    }

    /** A demo account shown on the sign-in page; it carries no password hash. */
    public record DemoAccount(String fullName, String email, String initials) {}

    @GetMapping("/")
    @Transactional(readOnly = true)
    public String home(Model model) {
        CurrentUser user = WebConfig.currentUser();
        if (user != null && SecurityConfig.homeOf(user.role()).isPresent()) {
            return "redirect:" + SecurityConfig.homeOf(user.role()).get();
        }
        if (showDemoAccounts) {
            List<UserAccount> all = accounts.findAllByOrderByAccountId().stream().filter(UserAccount::isActive).toList();
            Map<String, List<DemoAccount>> byRole = new LinkedHashMap<>();
            for (String role : ROLES) {
                byRole.put(role, all.stream().filter(a -> a.roleName().equals(role))
                        .map(a -> new DemoAccount(a.getFullName(), a.getEmail(),
                                new CurrentUser(a.getAccountId(), a.getFullName(), role, null).initials())).toList());
            }
            model.addAttribute("demoAccounts", byRole);
            model.addAttribute("demoPassword", demoPassword);
        }
        return "home";
    }
}
