package com.saigonbite.ofdh.config;

import com.saigonbite.ofdh.view.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.web.servlet.HandlerInterceptor;

/** NFR2: every role restriction is enforced on the server, by URL prefix. Author: 523H0009. */
public class RoleInterceptor implements HandlerInterceptor {
    private static final Map<String, String> PREFIX_ROLE = Map.of(
            "/customer", "Customer", "/kitchen", "Kitchen", "/shipper", "Shipper", "/admin", "Admin", "/manager", "Manager");

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        String path = req.getRequestURI().substring(req.getContextPath().length());
        for (Map.Entry<String, String> e : PREFIX_ROLE.entrySet()) {
            if (path.startsWith(e.getKey() + "/") || path.equals(e.getKey())) {
                Object u = req.getSession(true).getAttribute(CurrentUser.SESSION_KEY);
                if (u == null) {
                    res.sendRedirect(req.getContextPath() + "/");
                    return false;
                }
                if (!e.getValue().equals(((CurrentUser) u).role())) {
                    res.sendError(HttpServletResponse.SC_FORBIDDEN, "This page is for the " + e.getValue() + " role.");
                    return false;
                }
            }
        }
        return true;
    }
}
