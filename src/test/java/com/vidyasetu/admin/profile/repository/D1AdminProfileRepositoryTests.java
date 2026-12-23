package com.vidyasetu.admin.profile.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.vidyasetu.admin.profile.dto.AdminProfileSummary;
import com.vidyasetu.admin.profile.dto.AdminProfileStatus;
import com.vidyasetu.cloudflare.CloudflareD1Client;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class D1AdminProfileRepositoryTests {
	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void teacherSummariesIncludeNameFromCurrentRevision() throws Exception {
		assertSummaryIncludesName(
				AdminProfileType.TEACHER,
				"json_extract(r.profile_json, '$.personalDetails.fullName') AS full_name");
	}

	@Test
	void studentSummariesIncludeNameFromCurrentRevision() throws Exception {
		assertSummaryIncludesName(AdminProfileType.STUDENT, "r.full_name AS full_name");
	}

	private void assertSummaryIncludesName(AdminProfileType type, String expectedNameExpression) throws Exception {
		CloudflareD1Client d1Client = mock(CloudflareD1Client.class);
		JsonNode row = objectMapper.readTree("""
				{
				  "profile_id": "profile-id",
				  "user_id": "user-id",
				  "profile_status": "APPROVED",
				  "version": 3,
				  "updated_at": "2026-12-23T12:00:00Z",
				  "full_name": "Profile Owner"
				}
				""");
		when(d1Client.queryRows(anyString(), anyList())).thenReturn(List.of(row));

		List<AdminProfileSummary> summaries = new D1AdminProfileRepository(d1Client)
				.findSummaries(type, AdminProfileStatus.APPROVED, 50, 0);

		assertEquals("Profile Owner", summaries.get(0).fullName());
		ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
		verify(d1Client).queryRows(sql.capture(), anyList());
		assertTrue(sql.getValue().contains(expectedNameExpression));
	}
}
