package com.vidyasetu.admin.profile.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.vidyasetu.admin.profile.repository.AdminProfileRepository;
import com.vidyasetu.admin.profile.repository.AdminProfileType;
import com.vidyasetu.student.dto.StudentProfileSubmitRequest;
import com.vidyasetu.student.service.StudentProfileService;
import com.vidyasetu.teacher.service.TeacherProfileService;

class AdminProfileServiceTests {
	private static final String PROFILE_ID = "profile-id";
	private static final String USER_ID = "user-id";

	private final AdminProfileRepository adminProfileRepository = mock(AdminProfileRepository.class);
	private final StudentProfileService studentProfileService = mock(StudentProfileService.class);
	private final TeacherProfileService teacherProfileService = mock(TeacherProfileService.class);
	private final AdminProfileService service = new AdminProfileService(
			adminProfileRepository, studentProfileService, teacherProfileService);

	@Test
	void submitsStudentProfileForReviewByProfileId() {
		StudentProfileSubmitRequest request = new StudentProfileSubmitRequest(6);
		when(adminProfileRepository.findUserId(AdminProfileType.STUDENT, PROFILE_ID))
				.thenReturn(Optional.of(USER_ID));

		service.submitStudent(PROFILE_ID, request);

		verify(studentProfileService).submit(USER_ID, request);
	}

	@Test
	void submitsTeacherProfileForReviewByProfileId() {
		StudentProfileSubmitRequest request = new StudentProfileSubmitRequest(6);
		when(adminProfileRepository.findUserId(AdminProfileType.TEACHER, PROFILE_ID))
				.thenReturn(Optional.of(USER_ID));

		service.submitTeacher(PROFILE_ID, request);

		verify(teacherProfileService).submit(USER_ID, request);
	}
}
