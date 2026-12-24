package com.vidyasetu.auth.security;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class ApiRateLimitFilter extends OncePerRequestFilter {
	private static final int CLEANUP_INTERVAL = 256;

	private final int maxRequests;
	private final long windowMillis;
	private final Clock clock;
	private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
	private final AtomicLong requestCount = new AtomicLong();

	@Autowired
	public ApiRateLimitFilter(
			@Value("${app.rate-limit.max-requests:5}") int maxRequests,
			@Value("${app.rate-limit.window-seconds:1}") long windowSeconds) {
		this(maxRequests, Duration.ofSeconds(windowSeconds), Clock.systemUTC());
	}

	ApiRateLimitFilter(int maxRequests, Duration window, Clock clock) {
		if (maxRequests < 1) {
			throw new IllegalArgumentException("Rate limit max-requests must be positive.");
		}
		if (window.isZero() || window.isNegative() || window.toMillis() == 0) {
			throw new IllegalArgumentException("Rate limit window must be at least one millisecond.");
		}
		this.maxRequests = maxRequests;
		this.windowMillis = window.toMillis();
		this.clock = clock;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !request.getServletPath().startsWith("/api/v1/") || "OPTIONS".equals(request.getMethod());
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		long now = clock.millis();
		long windowStart = now - Math.floorMod(now, windowMillis);
		String clientAddress = request.getRemoteAddr();
		if (clientAddress == null || clientAddress.isBlank()) {
			clientAddress = "unknown";
		}

		AtomicReference<Decision> decision = new AtomicReference<>();
		String key = clientAddress;
		windows.compute(key, (ignored, current) -> {
			Window active = current == null || current.startMillis() != windowStart
					? new Window(windowStart, 0)
					: current;
			if (active.count() >= maxRequests) {
				decision.set(new Decision(false, 0, windowStart + windowMillis));
				return active;
			}
			int count = active.count() + 1;
			decision.set(new Decision(true, maxRequests - count, windowStart + windowMillis));
			return new Window(windowStart, count);
		});

		Decision result = decision.get();
		long resetSeconds = (result.resetAtMillis() + 999) / 1000;
		response.setHeader("X-RateLimit-Limit", Integer.toString(maxRequests));
		response.setHeader("X-RateLimit-Remaining", Integer.toString(result.remaining()));
		response.setHeader("X-RateLimit-Reset", Long.toString(resetSeconds));

		if (!result.allowed()) {
			long retryAfterSeconds = Math.max(1, (result.resetAtMillis() - now + 999) / 1000);
			response.setHeader("Retry-After", Long.toString(retryAfterSeconds));
			response.setStatus(429);
			response.setContentType("application/json");
			response.setCharacterEncoding("UTF-8");
			response.getWriter().write("{\"error\":\"Too many requests. Please try again later.\"}");
			return;
		}

		if ((requestCount.incrementAndGet() & (CLEANUP_INTERVAL - 1)) == 0) {
			windows.entrySet().removeIf(entry ->
					entry.getValue().startMillis() + windowMillis <= now);
		}
		filterChain.doFilter(request, response);
	}

	private record Window(long startMillis, int count) {
	}

	private record Decision(boolean allowed, int remaining, long resetAtMillis) {
	}
}
