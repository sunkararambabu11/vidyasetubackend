package com.vidyasetu.cloudflare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

class CloudflareD1ClientTests {
	@Test
	void batchPostsParameterizedStatementsAndReadsEachResult() throws IOException {
		AtomicReference<String> requestBody = new AtomicReference<>();
		AtomicReference<String> backendSecret = new AtomicReference<>();
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/batch", exchange -> {
			requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			backendSecret.set(exchange.getRequestHeaders().getFirst("X-Backend-Secret"));
			byte[] response = """
					{"success":true,"result":[
					  {"results":[{"value":1}],"meta":{"changes":0}},
					  {"results":[{"value":2}],"meta":{"changes":1}}
					]}
					""".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, response.length);
			exchange.getResponseBody().write(response);
			exchange.close();
		});
		server.start();
		try {
			CloudflareD1Client client = new CloudflareD1Client(
					"http://127.0.0.1:" + server.getAddress().getPort(), "test-secret");
			List<tools.jackson.databind.JsonNode> results = client.batch(List.of(
					new D1BatchStatement("SELECT ? AS value", List.of(1)),
					new D1BatchStatement("SELECT ? AS value", List.of(2))));

			assertEquals("test-secret", backendSecret.get());
			assertTrue(requestBody.get().contains("\"statements\""));
			assertTrue(requestBody.get().contains("SELECT ? AS value"));
			assertEquals(2, results.size());
			assertEquals(1, client.batchChanges(results.get(1)));
			assertEquals(2, results.get(1).path("results").path(0).path("value").asInt());
		} finally {
			server.stop(0);
		}
	}

	@Test
	void rejectsEmptyBatchBeforeCallingWorker() {
		CloudflareD1Client client = new CloudflareD1Client("http://127.0.0.1:1", "test-secret");

		assertThrows(IllegalArgumentException.class, () -> client.batch(List.of()));
	}
}
