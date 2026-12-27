package com.vidyasetu.auth.security;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.auth.model.UserAccount;
import com.vidyasetu.auth.repository.UserRepository;
import com.vidyasetu.auth.service.JwtService;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
	private final JwtService jwtService;
	private final UserRepository userRepository;

	public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository) {
		this.jwtService = jwtService;
		this.userRepository = userRepository;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getServletPath();
		return path.equals("/api/v1/auth/register")
				|| path.equals("/api/v1/auth/verify-registration")
				|| path.equals("/api/v1/auth/login")
				|| path.equals("/api/v1/auth/refresh")
				|| path.equals("/api/v1/auth/logout")
				|| path.equals("/api/v1/auth/forgot-password")
				|| path.equals("/api/v1/auth/reset-password-token");
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (authorization != null && authorization.startsWith("Bearer ")) {
			try {
				Claims claims = jwtService.parseToken(authorization.substring(7));
				UserAccount user = userRepository.findById(claims.getSubject())
						.orElseThrow(() -> new JwtException("Account not found."));
				if (!jwtService.hasCurrentSessionVersion(claims, user)) {
					throw new JwtException("Session has been invalidated.");
				}
				UserRole role = UserRole.valueOf(claims.get("role", String.class));
				UsernamePasswordAuthenticationToken authentication =
						new UsernamePasswordAuthenticationToken(
								claims.getSubject(),
								null,
								List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
				SecurityContextHolder.getContext().setAuthentication(authentication);
			} catch (JwtException | IllegalArgumentException exception) {
				SecurityContextHolder.clearContext();
				response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired bearer token.");
				return;
			}
		}
		filterChain.doFilter(request, response);
	}
}
