package com.vidyasetu.announcement.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.vidyasetu.announcement.dto.AnnouncementRequest;
import com.vidyasetu.announcement.dto.AnnouncementResponse;
import com.vidyasetu.announcement.repository.AnnouncementRepository;
import com.vidyasetu.announcement.service.AnnouncementExceptions.AnnouncementConflictException;
import com.vidyasetu.announcement.service.AnnouncementExceptions.AnnouncementNotFoundException;
import com.vidyasetu.announcement.service.AnnouncementExceptions.AnnouncementWriteException;

@Service
public class AnnouncementService {
	private final AnnouncementRepository announcementRepository;

	public AnnouncementService(AnnouncementRepository announcementRepository) {
		this.announcementRepository = announcementRepository;
	}

	public AnnouncementResponse create(String adminUserId, AnnouncementRequest request) {
		String announcementId = UUID.randomUUID().toString();
		if (!announcementRepository.create(announcementId, adminUserId, request.description().trim())) {
			throw new AnnouncementConflictException();
		}
		return announcementRepository.findById(announcementId)
				.orElseThrow(AnnouncementWriteException::new);
	}

	public AnnouncementResponse update(String announcementId, AnnouncementRequest request) {
		if (!announcementRepository.update(announcementId, request.description().trim())) {
			throw new AnnouncementNotFoundException();
		}
		return announcementRepository.findById(announcementId)
				.orElseThrow(AnnouncementNotFoundException::new);
	}

	public void delete(String announcementId) {
		if (!announcementRepository.delete(announcementId)) {
			throw new AnnouncementNotFoundException();
		}
	}

	public List<AnnouncementResponse> list(int limit, int offset) {
		return announcementRepository.findPublished(limit, offset);
	}
}
