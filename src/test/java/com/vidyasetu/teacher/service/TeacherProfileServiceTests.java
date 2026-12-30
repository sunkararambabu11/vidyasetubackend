package com.vidyasetu.teacher.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.vidyasetu.student.dto.StudentProfileSubmitRequest;
import com.vidyasetu.student.service.StudentProfileExceptions.InvalidStudentProfileException;
import com.vidyasetu.student.service.StudentProfileExceptions.StudentProfileConflictException;
import com.vidyasetu.teacher.dto.TeacherProfileRequest;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.Availability;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.EducationDetails;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.PersonalDetails;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.TeachingArea;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.TeachingExpertise;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.TimeSlot;
import com.vidyasetu.teacher.dto.TeacherProfileResponse;
import com.vidyasetu.teacher.dto.TeacherProfileUpdateRequest;
import com.vidyasetu.teacher.repository.TeacherProfileRepository;

class TeacherProfileServiceTests {
	private final FakeTeacherProfileRepository repository = new FakeTeacherProfileRepository();
	private final TeacherProfileService service = new TeacherProfileService(repository);

	@Test
	void createsUpdatesAndSubmitsProfileWithVersionChecks() {
		TeacherProfileResponse created = service.create("teacher-id", validRequest());
		assertEquals("DRAFT", created.profileStatus());
		assertEquals(1, created.version());

		TeacherProfileResponse updated = service.update(
				"teacher-id", new TeacherProfileUpdateRequest(1, validRequest()));
		assertEquals(2, updated.version());

		TeacherProfileResponse submitted = service.submit("teacher-id", new StudentProfileSubmitRequest(2));
		assertEquals("PENDING", submitted.profileStatus());
		assertEquals(3, submitted.version());

		assertThrows(
				StudentProfileConflictException.class,
				() -> service.submit("teacher-id", new StudentProfileSubmitRequest(2)));
	}

	@Test
	void rejectsInactiveCatalogAreas() {
		repository.activeAreas = false;
		assertThrows(InvalidStudentProfileException.class, () -> service.create("teacher-id", validRequest()));
	}

	@Test
	void rejectsDuplicateTeachingAreas() {
		TeacherProfileRequest valid = validRequest();
		TeachingExpertise duplicateAreas = new TeachingExpertise(
				List.of(valid.teachingExpertise().areas().get(0), valid.teachingExpertise().areas().get(0)),
				"ONLINE");
		TeacherProfileRequest invalid = new TeacherProfileRequest(
				valid.personalDetails(),
				valid.educationDetails(),
				duplicateAreas,
				valid.availability());

		assertThrows(InvalidStudentProfileException.class, () -> service.create("teacher-id", invalid));
	}

	@Test
	void acceptsMultipleCategoriesAndSubjects() {
		TeacherProfileRequest valid = validRequest();
		TeachingArea schoolArea = new TeachingArea(
				"1", "math-id", "Math and Science tutoring", 5,
				List.of("Class 8"), List.of(), List.of(), List.of("math-id", "science-id"));
		TeachingArea competitiveArea = new TeachingArea(
				"2", "exam-id", "Exam preparation", 3,
				List.of(), List.of("JEE"), List.of(), List.of("exam-id"));
		TeacherProfileRequest multiArea = new TeacherProfileRequest(
				valid.personalDetails(),
				valid.educationDetails(),
				new TeachingExpertise(List.of(schoolArea, competitiveArea), "ONLINE"),
				valid.availability());

		TeacherProfileResponse created = service.create("teacher-id", multiArea);

		assertEquals("DRAFT", created.profileStatus());
		assertEquals(2, created.teachingExpertise().areas().size());
	}

	private TeacherProfileRequest validRequest() {
		return new TeacherProfileRequest(
				new PersonalDetails(
						"A Teacher", "teacher@example.com", "+911234567890", null, "Street address"),
				new EducationDetails("B.Ed", "Mathematics", 2018),
				new TeachingExpertise(
						List.of(new TeachingArea(
								"1", "math-id", "Mathematics tutoring", 5,
								List.of("Class 8", "Class 9"), List.of(), List.of())),
						"ONLINE"),
				new Availability(
						List.of("MONDAY", "WEDNESDAY"), "17:00", "19:00",
						List.of(new TimeSlot("19:30", "20:30")), "ONLINE"));
	}

	private static class FakeTeacherProfileRepository implements TeacherProfileRepository {
		private boolean activeAreas = true;
		private String owner;
		private TeacherProfileResponse profile;

		@Override
		public Optional<TeacherProfileResponse> findByUserId(String userId) {
			return userId.equals(owner) ? Optional.ofNullable(profile) : Optional.empty();
		}

		@Override
		public boolean areActiveCategorySubcategories(List<TeacherProfileRequest.TeachingArea> areas) {
			return activeAreas;
		}

		@Override
		public boolean create(String userId, TeacherProfileRequest request) {
			if (profile != null) {
				return false;
			}
			owner = userId;
			profile = response(request, "DRAFT", 1);
			return true;
		}

		@Override
		public boolean update(String userId, int expectedVersion, TeacherProfileRequest request) {
			if (profile == null || profile.version() != expectedVersion) {
				return false;
			}
			profile = response(request, "DRAFT", expectedVersion + 1);
			return true;
		}

		@Override
		public boolean submit(String userId, int expectedVersion) {
			if (profile == null || profile.version() != expectedVersion
					|| !"DRAFT".equals(profile.profileStatus())) {
				return false;
			}
			profile = new TeacherProfileResponse(
					profile.profileId(), "PENDING", expectedVersion + 1, null,
					profile.personalDetails(), profile.educationDetails(),
					profile.teachingExpertise(), profile.availability());
			return true;
		}

		private TeacherProfileResponse response(TeacherProfileRequest request, String status, int version) {
			return new TeacherProfileResponse(
					"profile-id", status, version, null,
					request.personalDetails(), request.educationDetails(),
					request.teachingExpertise(), request.availability());
		}
	}
}
