package com.saigonbite.ofdh;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.saigonbite.ofdh.config.AccountPrincipal;
import com.saigonbite.ofdh.view.CurrentUser;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Signs a MockMvc request in as a seeded account, the way Spring Security would after a password check. Author: 523H0009. */
final class TestAuth {
    private TestAuth() {
    }

    static RequestPostProcessor as(long accountId, String role, Long hubId) {
        return user(new AccountPrincipal(new CurrentUser(accountId, "Test " + role, role, hubId), "test" + accountId + "@saigonbite.test",
                null, true));
    }
}
