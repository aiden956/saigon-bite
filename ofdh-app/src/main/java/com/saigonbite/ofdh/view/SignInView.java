package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.dataaccess.UserAccountRepository;
import com.saigonbite.ofdh.domain.KitchenStaff;
import com.saigonbite.ofdh.domain.UserAccount;
import jakarta.servlet.http.HttpSession;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Demo sign-in: choose one of the seeded accounts. The role and account ID go into the session and the server checks
 * them on every request (NFR2). Password sign-in is planned for Sprint 3. Author: 523H0009.
 */
@Controller
public class SignInView {
    private static final Map<String, String> HOME = Map.of("Customer", "/customer/order", "Kitchen", "/kitchen",
            "Shipper", "/shipper", "Admin", "/admin/hubs", "Manager", "/manager/reports");
    private final UserAccountRepository accounts;

    public SignInView(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/")
    @Transactional(readOnly = true)
    public String home(Model model, HttpSession session) {
        List<UserAccount> all = accounts.findAll().stream()
                .filter(a -> HOME.containsKey(a.roleName()))
                .sorted(Comparator.comparing(UserAccount::getAccountId)).toList();
        Map<String, List<UserAccount>> byRole = new LinkedHashMap<>();
        for (String role : List.of("Customer", "Kitchen", "Shipper", "Admin", "Manager")) {
            byRole.put(role, all.stream().filter(a -> a.roleName().equals(role)).collect(Collectors.toList()));
        }
        model.addAttribute("byRole", byRole);
        model.addAttribute("user", session.getAttribute(CurrentUser.SESSION_KEY));
        return "home";
    }

    @PostMapping("/signin")
    @Transactional(readOnly = true)
    public String signIn(@RequestParam Long accountId, HttpSession session) {
        UserAccount a = accounts.findById(accountId).orElseThrow();
        Long hubId = a instanceof KitchenStaff k ? k.getHub().getHubId() : null;
        session.setAttribute(CurrentUser.SESSION_KEY, new CurrentUser(a.getAccountId(), a.getFullName(), a.roleName(), hubId));
        return "redirect:" + HOME.get(a.roleName());
    }

    @GetMapping("/signout")
    public String signOut(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }
}
