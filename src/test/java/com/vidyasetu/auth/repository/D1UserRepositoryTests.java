package com.vidyasetu.auth.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.vidyasetu.cloudflare.CloudflareD1Client;

import tools.jackson.databind.ObjectMapper;

class D1UserRepositoryTests {
	@Test
	void readsSessionVersionFromUserRecord() {
		CloudflareD1Client client = mock(CloudflareD1Client.class);
		var row = new ObjectMapper().readTree("""
				{"id":"u","full_name":"User","email":"user@example.com",
				 "password_hash":"hash","role":"STUDENT","session_version":3}
				""");
		when(client.queryRows(anyString(), anyList())).thenReturn(List.of(row));

		assertEquals(3, new D1UserRepository(client).findById("u").orElseThrow().sessionVersion());
	}

	@Test
	void missingSessionVersionFailsClosed() {
		CloudflareD1Client client = mock(CloudflareD1Client.class);
		var row = new ObjectMapper().readTree("""
				{"id":"u","full_name":"User","email":"user@example.com",
				 "password_hash":"hash","role":"STUDENT"}
				""");
		when(client.queryRows(anyString(), anyList())).thenReturn(List.of(row));

		assertThrows(IllegalStateException.class, () -> new D1UserRepository(client).findById("u"));
	}

	@Test
	void passwordUpdateAlsoAdvancesSessionVersion() {
		CloudflareD1Client client = mock(CloudflareD1Client.class);
		when(client.changes(anyString(), anyList())).thenReturn(1L);
		assertTrue(new D1UserRepository(client).updatePassword("u", "hash"));

		ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
		verify(client).changes(sql.capture(), anyList());
		assertTrue(sql.getValue().contains("session_version = session_version + 1"));
	}
}
