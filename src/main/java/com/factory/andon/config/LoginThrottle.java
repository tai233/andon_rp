package com.factory.andon.config;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;

@Component
public class LoginThrottle {
    private static final int MAX = 8;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private final Map<String, Deque<Instant>> fails = new ConcurrentHashMap<>();

    public boolean isBlocked(String ip) {
        Deque<Instant> d = fails.get(ip);
        if (d == null) return false;
        synchronized (d) { prune(d); return d.size() >= MAX; }
    }

    private void prune(Deque<Instant> d) {
        Instant cut = Instant.now().minus(WINDOW);
        while (!d.isEmpty() && d.peekFirst().isBefore(cut)) d.pollFirst();
    }

    @EventListener
    public void onFailure(AuthenticationFailureBadCredentialsEvent e) {
        Deque<Instant> d = fails.computeIfAbsent(ip(e.getAuthentication()), k -> new ArrayDeque<>());
        synchronized (d) { prune(d); d.addLast(Instant.now()); }
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent e) {
        fails.remove(ip(e.getAuthentication()));
    }

    private String ip(Authentication a) {
        return a.getDetails() instanceof WebAuthenticationDetails w ? w.getRemoteAddress() : "unknown";
    }
}
