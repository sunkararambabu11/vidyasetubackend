package com.vidyasetu.admin.profile.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.vidyasetu.admin.profile.dto.AdminProfileReviewRequest;
import com.vidyasetu.admin.profile.dto.AdminProfileStatus;
import com.vidyasetu.admin.profile.dto.AdminProfileSummary;
import com.vidyasetu.cloudflare.CloudflareD1Client;
import com.vidyasetu.cloudflare.D1BatchStatement;

import tools.jackson.databind.JsonNode;

@Repository
public class D1AdminProfileRepository implements AdminProfileRepository {
	private final CloudflareD1Client d1Client;

	public D1AdminProfileRepository(CloudflareD1Client d1Client) {
		this.d1Client = d1Client;
	}

	@Override
	public List<AdminProfileSummary> findSummaries(
			AdminProfileType type,
			AdminProfileStatus status,
			int limit,
			int offset) {
		String fullNameExpression = type == AdminProfileType.STUDENT
				? "r.full_name"
				: "json_extract(r.profile_json, '$.personalDetails.fullName')";
		String sql = "SELECT p.id AS profile_id, p.user_id, p.profile_status, p.version, p.updated_at, "
				+ fullNameExpression + " AS full_name FROM " + type.profileTable() + " p"
				+ " JOIN " + type.revisionTable() + " r ON r.id = p.current_revision_id"
				+ " WHERE p.profile_status = ? ORDER BY p.updated_at DESC LIMIT ? OFFSET ?";
		List<JsonNode> rows = d1Client.queryRows(sql, List.of(status.name(), limit, offset));
		List<AdminProfileSummary> summaries = new ArrayList<>();
		for (JsonNode row : rows) {
			summaries.add(new AdminProfileSummary(
					text(row, "profile_id"),
					text(row, "full_name"),
					text(row, "user_id"),
					text(row, "profile_status"),
					row.path("version").asInt(),
					text(row, "updated_at")));
		}
		return List.copyOf(summaries);
	}

	@Override
	public Optional<String> findUserId(AdminProfileType type, String profileId) {
		return d1Client.queryRows(
				"SELECT user_id FROM " + type.profileTable() + " WHERE id = ? LIMIT 1",
				List.of(profileId)).stream()
				.findFirst()
				.map(row -> text(row, "user_id"));
	}

	@Override
	public boolean review(
			AdminProfileType type,
			String profileId,
			int expectedVersion,
			String adminUserId,
			AdminProfileReviewRequest.Decision decision,
			String rejectionReason) {
		String profileTable = type.profileTable();
		String revisionTable = type.revisionTable();
		String nextStatus = decision.name().equals("APPROVE") ? "APPROVED" : "REJECTED";
		String reason = rejectionReason == null ? "" : rejectionReason.trim();
		List<D1BatchStatement> statements = List.of(
				new D1BatchStatement(
						"UPDATE " + profileTable
								+ " SET profile_status = ?,"
								+ " approved_revision_id = CASE WHEN ? = 'APPROVED' THEN current_revision_id ELSE NULL END,"
								+ " reviewed_by = ?, reviewed_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now'),"
								+ " rejection_reason = NULLIF(?, ''), version = version + 1,"
								+ " updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
								+ " WHERE id = ? AND version = ? AND profile_status IN ('PENDING', 'UNDER_REVIEW')"
								+ " AND EXISTS (SELECT 1 FROM " + revisionTable + " r"
								+ " WHERE r.id = " + profileTable + ".current_revision_id"
								+ " AND r.profile_status IN ('PENDING', 'UNDER_REVIEW'))",
						List.of(nextStatus, nextStatus, adminUserId, reason, profileId, expectedVersion)),
				new D1BatchStatement(
						"UPDATE " + revisionTable
								+ " SET profile_status = ?, updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
								+ " WHERE id = (SELECT current_revision_id FROM " + profileTable
								+ " WHERE id = ? AND version = ? AND profile_status = ?)"
								+ " AND profile_status IN ('PENDING', 'UNDER_REVIEW')",
						List.of(nextStatus, profileId, expectedVersion + 1, nextStatus)));
		List<JsonNode> results = d1Client.batch(statements);
		return d1Client.batchChanges(results.get(0)) == 1
				&& d1Client.batchChanges(results.get(1)) == 1;
	}

	@Override
	public boolean delete(AdminProfileType type, String profileId, int expectedVersion) {
		return d1Client.changes(
				"DELETE FROM " + type.profileTable() + " WHERE id = ? AND version = ?",
				List.of(profileId, expectedVersion)) == 1;
	}

	private String text(JsonNode row, String name) {
		JsonNode value = row.get(name);
		if (value == null || value.isNull()) {
			throw new IllegalStateException("Cloudflare D1 admin profile result is missing " + name + ".");
		}
		return value.asString();
	}
}
