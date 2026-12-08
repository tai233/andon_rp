package com.factory.andon.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

public class LoginThrottleFilter extends OncePerRequestFilter {
    private final LoginThrottle throttle;

    public LoginThrottleFilter(LoginThrottle throttle) { this.throttle = throttle; }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if ("POST".equals(req.getMethod())
                && (req.getContextPath() + "/login").equals(req.getRequestURI())
                && throttle.isBlocked(req.getRemoteAddr())) {
            res.sendRedirect(req.getContextPath() + "/login?locked");
            return;
        }
        chain.doFilter(req, res);
    }
}
