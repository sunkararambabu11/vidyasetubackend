package com.vidyasetu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.vidyasetu.auth.model.UserAccount;
import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.auth.repository.UserRepository;
import com.vidyasetu.auth.service.JwtService;

@SpringBootTest(
		webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "app.rate-limit.max-requests=100")
class VidyaSetuBackendApplicationTests {
	@Value("${local.server.port}")
	private int port;
	@Autowired
	private JwtService jwtService;
	@MockitoBean
	private UserRepository userRepository;

	@Test
	void contextLoads() {
	}

	@Test
	void rootIsPublicAndReportsServiceStatus() throws Exception {
		HttpResponse<String> response = get("/");

		assertEquals(200, response.statusCode());
		assertTrue(response.body().contains("\"service\":\"vidya-setu-backend\""));
		assertTrue(response.body().contains("\"status\":\"UP\""));
	}

	@Test
	void otherRoutesStillRequireAuthentication() throws Exception {
		assertEquals(401, get("/api/v1/private").statusCode());
		assertEquals(401, get("/api/v1/catalog/categories").statusCode());
		assertEquals(401, get("/api/v1/admin/catalog/categories").statusCode());
		assertEquals(401, get("/api/v1/student/profile").statusCode());
		assertEquals(401, get("/api/v1/profiles/me").statusCode());
	}

	@Test
	void passwordResetEndpointsArePublicButLegacyEmailOnlyResetIsDisabled() throws Exception {
		assertEquals(400, post("/api/v1/auth/forgot-password", "{}").statusCode());
		assertEquals(400, post("/api/v1/auth/reset-password-token", "{}").statusCode());
		assertEquals(401, post("/api/v1/users/passwords", "{}").statusCode());
		UserAccount admin = new UserAccount("admin-id", "Admin", "admin@example.com", "unused", UserRole.ADMIN);
		when(userRepository.findById(admin.id())).thenReturn(Optional.of(admin));
		String token = jwtService.issueToken(admin);
		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:" + port + "/api/v1/users/passwords"))
				.header("Authorization", "Bearer " + token)
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{}"))
				.build();
		assertEquals(403, HttpClient.newHttpClient()
				.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
	}

	@Test
	void nonAdminTokenCannotAccessAdminCatalog() throws Exception {
		UserAccount student = new UserAccount(
				"student-id", "Student", "student@example.com", "unused", UserRole.STUDENT);
		when(userRepository.findById(student.id())).thenReturn(Optional.of(student));
		String token = jwtService.issueToken(student);
		assertEquals("STUDENT", jwtService.parseToken(token).get("role", String.class));
		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:" + port + "/api/v1/admin/catalog/categories"))
				.header("Authorization", "Bearer " + token)
				.GET()
				.build();

		HttpResponse<String> response = HttpClient.newHttpClient()
				.send(request, HttpResponse.BodyHandlers.ofString());
		assertEquals(403, response.statusCode(), response.body());
	}

	@Test
	void nonStudentTokenCannotAccessStudentProfile() throws Exception {
		UserAccount teacher = new UserAccount(
				"teacher-id", "Teacher", "teacher@example.com", "unused", UserRole.TEACHER);
		when(userRepository.findById(teacher.id())).thenReturn(Optional.of(teacher));
		String token = jwtService.issueToken(teacher);
		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:" + port + "/api/v1/student/profile"))
				.header("Authorization", "Bearer " + token)
				.GET()
				.build();

		HttpResponse<String> response = HttpClient.newHttpClient()
				.send(request, HttpResponse.BodyHandlers.ofString());
		assertEquals(403, response.statusCode(), response.body());
	}

	private HttpResponse<String> get(String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:" + port + path))
				.GET()
				.build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> post(String path, String body) throws Exception {
		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:" + port + path))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body))
				.build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
	}

}
