package com.vidyasetu.announcement.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.vidyasetu.announcement.dto.AnnouncementResponse;
import com.vidyasetu.cloudflare.CloudflareD1Client;

import tools.jackson.databind.JsonNode;

@Repository
public class D1AnnouncementRepository implements AnnouncementRepository {
	private static final String ANNOUNCEMENT_COLUMNS =
			"SELECT id AS announcement_id, description, created_at FROM announcements ";

	private final CloudflareD1Client d1Client;

	public D1AnnouncementRepository(CloudflareD1Client d1Client) {
		this.d1Client = d1Client;
	}

	@Override
	public boolean create(String announcementId, String adminUserId, String description) {
		return d1Client.changes(
				"INSERT INTO announcements (id, created_by, description) VALUES (?, ?, ?)",
				List.of(announcementId, adminUserId, description)) == 1;
	}

	@Override
	public boolean update(String announcementId, String description) {
		return d1Client.changes(
				"UPDATE announcements SET description = ? WHERE id = ?",
				List.of(description, announcementId)) == 1;
	}

	@Override
	public boolean delete(String announcementId) {
		return d1Client.changes(
				"DELETE FROM announcements WHERE id = ?",
				List.of(announcementId)) == 1;
	}

	@Override
	public Optional<AnnouncementResponse> findById(String announcementId) {
		return d1Client.queryRows(
				ANNOUNCEMENT_COLUMNS + "WHERE id = ? LIMIT 1",
				List.of(announcementId)).stream()
				.findFirst()
				.map(this::toResponse);
	}

	@Override
	public List<AnnouncementResponse> findPublished(int limit, int offset) {
		List<JsonNode> rows = d1Client.queryRows(
				ANNOUNCEMENT_COLUMNS + "ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?",
				List.of(limit, offset));
		List<AnnouncementResponse> announcements = new ArrayList<>();
		for (JsonNode row : rows) {
			announcements.add(toResponse(row));
		}
		return List.copyOf(announcements);
	}

	private AnnouncementResponse toResponse(JsonNode row) {
		return new AnnouncementResponse(
				text(row, "announcement_id"),
				text(row, "description"),
				text(row, "created_at"));
	}

	private String text(JsonNode row, String name) {
		JsonNode value = row.get(name);
		if (value == null || value.isNull()) {
			throw new IllegalStateException("Cloudflare D1 announcement result is missing " + name + ".");
		}
		return value.asString();
	}
}
