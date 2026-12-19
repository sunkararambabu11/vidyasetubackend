package com.vidyasetu.announcement.repository;

import java.util.List;
import java.util.Optional;

import com.vidyasetu.announcement.dto.AnnouncementResponse;

public interface AnnouncementRepository {
	boolean create(String announcementId, String adminUserId, String description);

	boolean update(String announcementId, String description);

	boolean delete(String announcementId);

	Optional<AnnouncementResponse> findById(String announcementId);

	List<AnnouncementResponse> findPublished(int limit, int offset);
}
