package com.vidyasetu.admin.profile.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.vidyasetu.admin.profile.dto.AdminProfileReviewRequest;
import com.vidyasetu.admin.profile.dto.AdminProfileStatus;
import com.vidyasetu.admin.profile.dto.AdminProfileSummary;
import com.vidyasetu.admin.profile.repository.AdminProfileRepository;
import com.vidyasetu.admin.profile.repository.AdminProfileType;
import com.vidyasetu.student.dto.StudentProfileResponse;
import com.vidyasetu.student.dto.StudentProfileSubmitRequest;
import com.vidyasetu.student.dto.StudentProfileUpdateRequest;
import com.vidyasetu.student.service.StudentProfileService;
import com.vidyasetu.teacher.dto.TeacherProfileResponse;
import com.vidyasetu.teacher.dto.TeacherProfileUpdateRequest;
import com.vidyasetu.teacher.service.TeacherProfileService;

import static com.vidyasetu.admin.profile.service.AdminProfileExceptions.AdminProfileConflictException;
import static com.vidyasetu.admin.profile.service.AdminProfileExceptions.AdminProfileNotFoundException;
import static com.vidyasetu.admin.profile.service.AdminProfileExceptions.InvalidAdminProfileReviewException;

@Service
public class AdminProfileService {
	private final AdminProfileRepository adminProfileRepository;
	private final StudentProfileService studentProfileService;
	private final TeacherProfileService teacherProfileService;

	public AdminProfileService(
			AdminProfileRepository adminProfileRepository,
			StudentProfileService studentProfileService,
			TeacherProfileService teacherProfileService) {
		this.adminProfileRepository = adminProfileRepository;
		this.studentProfileService = studentProfileService;
		this.teacherProfileService = teacherProfileService;
	}

	public List<AdminProfileSummary> list(
			AdminProfileType type,
			AdminProfileStatus status,
			int limit,
			int offset) {
		return adminProfileRepository.findSummaries(type, status, limit, offset);
	}

	public StudentProfileResponse getStudent(String profileId) {
		return studentProfileService.getByUserId(findUserId(AdminProfileType.STUDENT, profileId));
	}

	public TeacherProfileResponse getTeacher(String profileId) {
		return teacherProfileService.getByUserId(findUserId(AdminProfileType.TEACHER, profileId));
	}

	public StudentProfileResponse updateStudent(String profileId, StudentProfileUpdateRequest request) {
		return studentProfileService.update(findUserId(AdminProfileType.STUDENT, profileId), request);
	}

	public TeacherProfileResponse updateTeacher(String profileId, TeacherProfileUpdateRequest request) {
		return teacherProfileService.update(findUserId(AdminProfileType.TEACHER, profileId), request);
	}

	public StudentProfileResponse submitStudent(String profileId, StudentProfileSubmitRequest request) {
		return studentProfileService.submit(findUserId(AdminProfileType.STUDENT, profileId), request);
	}

	public TeacherProfileResponse submitTeacher(String profileId, StudentProfileSubmitRequest request) {
		return teacherProfileService.submit(findUserId(AdminProfileType.TEACHER, profileId), request);
	}

	public StudentProfileResponse reviewStudent(
			String profileId,
			String adminUserId,
			AdminProfileReviewRequest request) {
		validateReview(findUserId(AdminProfileType.STUDENT, profileId), AdminProfileType.STUDENT, profileId, request,
				adminUserId);
		return getStudent(profileId);
	}

	public TeacherProfileResponse reviewTeacher(
			String profileId,
			String adminUserId,
			AdminProfileReviewRequest request) {
		validateReview(findUserId(AdminProfileType.TEACHER, profileId), AdminProfileType.TEACHER, profileId, request,
				adminUserId);
		return getTeacher(profileId);
	}

	public void deleteStudent(String profileId, int expectedVersion) {
		delete(AdminProfileType.STUDENT, profileId, expectedVersion);
	}

	public void deleteTeacher(String profileId, int expectedVersion) {
		delete(AdminProfileType.TEACHER, profileId, expectedVersion);
	}

	private void validateReview(
			String userId,
			AdminProfileType type,
			String profileId,
			AdminProfileReviewRequest request,
			String adminUserId) {
		if (type == AdminProfileType.STUDENT) {
			var profile = studentProfileService.getByUserId(userId);
			validateReviewable(profile.profileStatus(), profile.version(), request.expectedVersion());
		} else {
			var profile = teacherProfileService.getByUserId(userId);
			validateReviewable(profile.profileStatus(), profile.version(), request.expectedVersion());
		}
		String reason = request.rejectionReason();
		if (request.decision() == AdminProfileReviewRequest.Decision.REJECT
				&& (reason == null || reason.isBlank())) {
			throw new InvalidAdminProfileReviewException("A rejectionReason is required when rejecting a profile.");
		}
		if (request.decision() == AdminProfileReviewRequest.Decision.APPROVE
				&& reason != null && !reason.isBlank()) {
			throw new InvalidAdminProfileReviewException(
					"rejectionReason must be omitted when approving a profile.");
		}
		if (!adminProfileRepository.review(
				type, profileId, request.expectedVersion(), adminUserId, request.decision(), reason)) {
			throw new AdminProfileConflictException(
					"Profile changed during review; retrieve the latest version and retry.");
		}
	}

	private void validateReviewable(String status, int actualVersion, int expectedVersion) {
		if (actualVersion != expectedVersion) {
			throw new AdminProfileConflictException(
					"Profile changed since it was loaded; retrieve the latest version and retry.");
		}
		if (!"PENDING".equals(status) && !"UNDER_REVIEW".equals(status)) {
			throw new AdminProfileConflictException("Only a pending or under-review profile can be reviewed.");
		}
	}

	private void delete(AdminProfileType type, String profileId, int expectedVersion) {
		String userId = findUserId(type, profileId);
		if (type == AdminProfileType.STUDENT) {
			int currentVersion = studentProfileService.getByUserId(userId).version();
			if (currentVersion != expectedVersion) {
				throw new AdminProfileConflictException(
						"Profile changed since it was loaded; retrieve the latest version and retry.");
			}
		} else {
			int currentVersion = teacherProfileService.getByUserId(userId).version();
			if (currentVersion != expectedVersion) {
				throw new AdminProfileConflictException(
						"Profile changed since it was loaded; retrieve the latest version and retry.");
			}
		}
		if (!adminProfileRepository.delete(type, profileId, expectedVersion)) {
			throw new AdminProfileConflictException(
					"Profile changed during deletion; retrieve the latest version and retry.");
		}
	}

	private String findUserId(AdminProfileType type, String profileId) {
		return adminProfileRepository.findUserId(type, profileId)
				.orElseThrow(AdminProfileNotFoundException::new);
	}
}
