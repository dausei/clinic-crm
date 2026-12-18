package kz.kbtu.clinic.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import kz.kbtu.clinic.exception.ApiExceptionHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed-window, in-memory rate limit per client IP for the abuse-prone public endpoints
 * (login, signup, online booking). Good enough for one instance; swap for Redis when scaling out.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private record Rule(String name, int max, long windowMillis) {}

    private static final class Window {
        long start;
        int count;
    }

    private final Rule login, signup, booking;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final ObjectMapper mapper;

    public RateLimitFilter(ObjectMapper mapper,
                           @Value("${app.rate-limit.login.max}") int loginMax,
                           @Value("${app.rate-limit.login.window-seconds}") int loginWindow,
                           @Value("${app.rate-limit.signup.max}") int signupMax,
                           @Value("${app.rate-limit.signup.window-seconds}") int signupWindow,
                           @Value("${app.rate-limit.booking.max}") int bookingMax,
                           @Value("${app.rate-limit.booking.window-seconds}") int bookingWindow) {
        this.mapper = mapper;
        this.login = new Rule("login", loginMax, loginWindow * 1000L);
        this.signup = new Rule("signup", signupMax, signupWindow * 1000L);
        this.booking = new Rule("booking", bookingMax, bookingWindow * 1000L);
    }

    private Rule ruleFor(HttpServletRequest req) {
        if (!"POST".equals(req.getMethod())) return null;
        String path = req.getRequestURI();
        if (path.equals("/api/auth/login")) return login;
        if (path.equals("/api/auth/signup")) return signup;
        if (path.startsWith("/api/public/") && path.endsWith("/booking-requests")) return booking;
        return null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Rule rule = ruleFor(req);
        if (rule == null) {
            chain.doFilter(req, res);
            return;
        }
        String key = rule.name() + ":" + req.getRemoteAddr();
        long now = System.currentTimeMillis();
        if (windows.size() > 10_000) windows.values().removeIf(w -> now - w.start > 3_600_000L);
        Window w = windows.computeIfAbsent(key, k -> new Window());
        boolean allowed;
        long retryAfter = 0;
        synchronized (w) {
            if (now - w.start >= rule.windowMillis()) {
                w.start = now;
                w.count = 0;
            }
            allowed = ++w.count <= rule.max();
            retryAfter = Math.max(1, (w.start + rule.windowMillis() - now) / 1000);
        }
        if (allowed) {
            chain.doFilter(req, res);
        } else {
            res.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            res.setHeader("Retry-After", String.valueOf(retryAfter));
            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
            mapper.writeValue(res.getOutputStream(),
                    ApiExceptionHandler.body(HttpStatus.TOO_MANY_REQUESTS, "Too many requests, try again later"));
        }
    }
}
