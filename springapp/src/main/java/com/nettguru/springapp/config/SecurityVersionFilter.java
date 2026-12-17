
package com.nettguru.springapp.config;

import java.io.IOException;
import java.time.Duration;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.nettguru.springapp.entity.AdminUser;
import com.nettguru.springapp.repository.AdminUserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Component
public class SecurityVersionFilter extends OncePerRequestFilter {

    public static final String SESSION_SECURITY_VERSION =
            "NETTGURU_SECURITY_VERSION";

    public static final String SESSION_LAST_ACTIVITY =
            "NETTGURU_LAST_ACTIVITY";

    public static final long MAX_INACTIVITY_MILLIS =
            Duration.ofMinutes(31).toMillis();

    private final AdminUserRepository adminUserRepository;

    public SecurityVersionFilter(
            AdminUserRepository adminUserRepository) {

        this.adminUserRepository = adminUserRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        // Allow requests without an authenticated user.
        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            filterChain.doFilter(request, response);
            return;
        }

        HttpSession session = request.getSession(false);

        if (session == null) {
            rejectSession(request, response);
            return;
        }

        AdminUser adminUser = adminUserRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElse(null);

        // Reject missing or disabled accounts.
        if (adminUser == null || !adminUser.isEnabled()) {
            rejectSession(request, response);
            return;
        }

        // Validate security version.
        Object sessionVersionObject =
                session.getAttribute(SESSION_SECURITY_VERSION);

        if (!(sessionVersionObject instanceof Integer)) {
            rejectSession(request, response);
            return;
        }

        int sessionVersion = (Integer) sessionVersionObject;

        if (sessionVersion != adminUser.getSecurityVersion()) {
            rejectSession(request, response);
            return;
        }

        // Validate inactivity.
        Object lastActivityObject =
                session.getAttribute(SESSION_LAST_ACTIVITY);

        long currentTime = System.currentTimeMillis();

        // Initialize the timestamp for an existing session
        // created before inactivity tracking was introduced.
        if (!(lastActivityObject instanceof Long)) {

            session.setAttribute(
                    SESSION_LAST_ACTIVITY,
                    currentTime
            );

        } else {

            long lastActivity = (Long) lastActivityObject;

            if (currentTime - lastActivity >= MAX_INACTIVITY_MILLIS) {
                rejectSession(request, response);
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    // Invalidate the actual HTTP session and reject the request.
    private void rejectSession(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        SecurityContextHolder.clearContext();

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        response.getWriter().write(
                "{\"message\":\"Your session has expired. Please log in again.\"}"
        );
    }
}
