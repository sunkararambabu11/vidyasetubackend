package com.vidyasetu.auth.security;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.DispatcherType;

@Configuration
public class SecurityConfiguration {
	@Bean
	FilterRegistrationBean<JwtAuthenticationFilter> jwtAuthenticationFilterRegistration(
			JwtAuthenticationFilter jwtAuthenticationFilter) {
		FilterRegistrationBean<JwtAuthenticationFilter> registration =
				new FilterRegistrationBean<>(jwtAuthenticationFilter);
		registration.setEnabled(false);
		return registration;
	}

	@Bean
	FilterRegistrationBean<ApiRateLimitFilter> apiRateLimitFilterRegistration(
			ApiRateLimitFilter apiRateLimitFilter) {
		FilterRegistrationBean<ApiRateLimitFilter> registration =
				new FilterRegistrationBean<>(apiRateLimitFilter);
		registration.setEnabled(false);
		return registration;
	}

	@Bean
	SecurityFilterChain securityFilterChain(
			HttpSecurity http,
			JwtAuthenticationFilter jwtAuthenticationFilter,
			ApiRateLimitFilter apiRateLimitFilter,
			CorsConfigurationSource corsConfigurationSource) throws Exception {
		return http
				.cors(cors -> cors.configurationSource(corsConfigurationSource))
				.csrf(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(authorize -> authorize
						.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
						.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
						.requestMatchers("/api/v1/student/**").hasRole("STUDENT")
						.requestMatchers("/api/v1/profiles/**").hasAnyRole("STUDENT", "TEACHER")
						.requestMatchers("/api/v1/teacher/**").hasRole("TEACHER")
						.requestMatchers(HttpMethod.GET, "/api/v1/teachers/*/reviews/me").hasRole("STUDENT")
						.requestMatchers(HttpMethod.POST, "/api/v1/teachers/*/reviews").hasRole("STUDENT")
						.requestMatchers(HttpMethod.PUT, "/api/v1/teachers/*/reviews/me").hasRole("STUDENT")
						.requestMatchers(HttpMethod.GET, "/api/v1/teachers/**")
								.hasAnyRole("ADMIN", "STUDENT", "TEACHER")
						.requestMatchers("/api/v1/teachers/**").hasRole("STUDENT")
						.requestMatchers("/api/v1/announcements/**")
								.hasAnyRole("ADMIN", "STUDENT", "TEACHER")
						.requestMatchers("/", "/api/v1/auth/register", "/api/v1/auth/verify-registration",
								"/api/v1/auth/login",
								"/api/v1/auth/refresh", "/api/v1/auth/logout",
								"/api/v1/auth/forgot-password", "/api/v1/auth/reset-password-token")
						.permitAll()
						.requestMatchers(HttpMethod.POST, "/api/v1/users/passwords").denyAll()
						.anyRequest().authenticated())
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint((request, response, exception) ->
								response.sendError(401, "Authentication is required.")))
				.addFilterBefore(apiRateLimitFilter, SecurityContextHolderFilter.class)
				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
				.build();
	}

	@Bean
	CorsConfigurationSource corsConfigurationSource(
			@Value("${app.cors.allowed-origins:http://localhost:4200,http://127.0.0.1:4200,https://vidyasetufrontend.jjf48hhcm2.workers.dev,https://edvancedacademics.com,https://www.edvancedacademics.com}")
			List<String> allowedOrigins) {
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(allowedOrigins);
		configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
		configuration.setAllowCredentials(false);
		configuration.setMaxAge(3600L);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);
		return source;
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}
