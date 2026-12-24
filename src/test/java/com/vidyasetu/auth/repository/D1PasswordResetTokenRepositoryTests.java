package com.vidyasetu.auth.repository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.vidyasetu.cloudflare.CloudflareD1Client;
import com.vidyasetu.cloudflare.D1ApiException;
import com.vidyasetu.cloudflare.D1BatchStatement;

import tools.jackson.databind.JsonNode;

class D1PasswordResetTokenRepositoryTests {
	@Test
	void reportsSuccessfulAndRejectedAtomicUpdates() {
		CloudflareD1Client client = mock(CloudflareD1Client.class);
		JsonNode first = mock(JsonNode.class);
		JsonNode second = mock(JsonNode.class);
		when(client.batch(anyList())).thenReturn(List.of(first, second));
		when(client.batchChanges(first)).thenReturn(1L, 0L);
		when(client.batchChanges(second)).thenReturn(1L, 0L);
		D1PasswordResetTokenRepository repository = new D1PasswordResetTokenRepository(client);

		assertTrue(repository.updatePasswordAndConsumeToken("user", "hash", 100, "password-hash"));
		assertFalse(repository.updatePasswordAndConsumeToken("user", "hash", 100, "password-hash"));
	}

	@Test
	void rejectsInconsistentBatchResults() {
		CloudflareD1Client client = mock(CloudflareD1Client.class);
		JsonNode first = mock(JsonNode.class);
		JsonNode second = mock(JsonNode.class);
		when(client.batch(anyList())).thenReturn(List.of(first, second));
		when(client.batchChanges(first)).thenReturn(1L);
		when(client.batchChanges(second)).thenReturn(0L);

		assertThrows(D1ApiException.class, () -> new D1PasswordResetTokenRepository(client)
				.updatePasswordAndConsumeToken("user", "hash", 100, "password-hash"));
	}

	@Test
	void passwordUpdateAdvancesSessionVersionInSameBatch() {
		CloudflareD1Client client = mock(CloudflareD1Client.class);
		JsonNode first = mock(JsonNode.class);
		JsonNode second = mock(JsonNode.class);
		when(client.batch(anyList())).thenReturn(List.of(first, second));
		when(client.batchChanges(first)).thenReturn(1L);
		when(client.batchChanges(second)).thenReturn(1L);
		new D1PasswordResetTokenRepository(client)
				.updatePasswordAndConsumeToken("user", "hash", 100, "password-hash");

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<D1BatchStatement>> statements = ArgumentCaptor.forClass(List.class);
		verify(client).batch(statements.capture());
		assertTrue(statements.getValue().get(0).sql().contains("session_version = session_version + 1"));
	}
}
