package com.vidyasetu.auth.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.FilterChain;

class ApiRateLimitFilterTests {
	@Test
	void rejectsRequestsAfterClientLimitAndReturnsRetryHeaders() throws Exception {
		ApiRateLimitFilter filter = new ApiRateLimitFilter(
				2, Duration.ofMinutes(1), Clock.fixed(Instant.parse("2026-01-01T00:00:15Z"), ZoneOffset.UTC));
		AtomicInteger passedToChain = new AtomicInteger();

		MockHttpServletResponse first = request(filter, "192.0.2.1", passedToChain);
		MockHttpServletResponse second = request(filter, "192.0.2.1", passedToChain);
		MockHttpServletResponse limited = request(filter, "192.0.2.1", passedToChain);

		assertEquals(200, first.getStatus());
		assertEquals("1", first.getHeader("X-RateLimit-Remaining"));
		assertEquals(200, second.getStatus());
		assertEquals(429, limited.getStatus());
		assertEquals("0", limited.getHeader("X-RateLimit-Remaining"));
		assertEquals("45", limited.getHeader("Retry-After"));
		assertEquals(2, passedToChain.get());
	}

	@Test
	void tracksClientsIndependentlyAndDoesNotTrustForwardedAddressHeaders() throws Exception {
		ApiRateLimitFilter filter = new ApiRateLimitFilter(
				1, Duration.ofMinutes(1), Clock.fixed(Instant.parse("2026-01-01T00:00:15Z"), ZoneOffset.UTC));
		AtomicInteger passedToChain = new AtomicInteger();

		MockHttpServletResponse originalClient = request(filter, "192.0.2.1", "198.51.100.1", passedToChain);
		MockHttpServletResponse spoofedForwardingHeader = request(filter, "192.0.2.1", "203.0.113.5", passedToChain);
		MockHttpServletResponse separateClient = request(filter, "192.0.2.2", "203.0.113.5", passedToChain);

		assertEquals(200, originalClient.getStatus());
		assertEquals(429, spoofedForwardingHeader.getStatus());
		assertEquals(200, separateClient.getStatus());
		assertEquals(2, passedToChain.get());
	}

	private MockHttpServletResponse request(
			ApiRateLimitFilter filter,
			String remoteAddress,
			AtomicInteger passedToChain) throws Exception {
		return request(filter, remoteAddress, null, passedToChain);
	}

	private MockHttpServletResponse request(
			ApiRateLimitFilter filter,
			String remoteAddress,
			String forwardedAddress,
			AtomicInteger passedToChain) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/test");
		request.setServletPath("/api/v1/test");
		request.setRemoteAddr(remoteAddress);
		if (forwardedAddress != null) {
			request.addHeader("X-Forwarded-For", forwardedAddress);
		}
		MockHttpServletResponse response = new MockHttpServletResponse();
		FilterChain chain = (filteredRequest, filteredResponse) -> passedToChain.incrementAndGet();
		filter.doFilter(request, response, chain);
		return response;
	}
}
