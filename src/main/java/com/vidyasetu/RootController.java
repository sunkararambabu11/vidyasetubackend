package com.vidyasetu;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RootController {
	@GetMapping("/")
	public Map<String, String> root() {
		return Map.of(
				"service", "vidya-setu-backend",
				"status", "UP",
				"message", "Use POST /api/v1/auth/register or POST /api/v1/auth/login.");
	}
}
