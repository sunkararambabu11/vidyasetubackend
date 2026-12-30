package com.vidyasetu.student.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.vidyasetu.student.dto.StudentProfileRequest;
import com.vidyasetu.student.dto.StudentProfileRequest.Availability;
import com.vidyasetu.student.dto.StudentProfileRequest.EducationDetails;
import com.vidyasetu.student.dto.StudentProfileRequest.LearningNeeds;
import com.vidyasetu.student.dto.StudentProfileRequest.PersonalDetails;
import com.vidyasetu.student.dto.StudentProfileResponse;
import com.vidyasetu.student.dto.StudentProfileSubmitRequest;
import com.vidyasetu.student.dto.StudentProfileUpdateRequest;
import com.vidyasetu.student.repository.StudentProfileRepository;
import com.vidyasetu.student.service.StudentProfileExceptions.InvalidStudentProfileException;
import com.vidyasetu.student.service.StudentProfileExceptions.StudentProfileConflictException;

class StudentProfileServiceTests {
	private final FakeStudentProfileRepository repository = new FakeStudentProfileRepository();
	private final StudentProfileService service = new StudentProfileService(repository);

	@Test
	void createsAndSubmitsDraftWithVersionChecks() {
		StudentProfileResponse created = service.create("student-id", validRequest());

		assertEquals("DRAFT", created.profileStatus());
		assertEquals(1, created.version());
		assertEquals("student-id", repository.owner);

		StudentProfileResponse submitted = service.submit("student-id", new StudentProfileSubmitRequest(1));

		assertEquals("PENDING", submitted.profileStatus());
		assertEquals(2, submitted.version());
	}

	@Test
	void rejectsMismatchedCategorySubcategoryPair() {
		repository.activeCategoryPair = false;

		assertThrows(
				InvalidStudentProfileException.class,
				() -> service.create("student-id", validRequest()));
		assertTrue(repository.profile == null);
	}

	@Test
	void requiresGuardianDetailsForChildProfiles() {
		StudentProfileRequest invalid = new StudentProfileRequest(
				new PersonalDetails(
						"A Student", "student@example.com", "+911234567890", null, "Address",
						StudentProfileRequest.ProfileFor.MY_CHILD, null, null),
				validRequest().educationDetails(),
				validRequest().learningNeeds(),
				validRequest().availability());

		assertThrows(InvalidStudentProfileException.class, () -> service.create("student-id", invalid));
	}

	@Test
	void rejectsInvalidAvailabilityTimeRange() {
		StudentProfileRequest valid = validRequest();
		StudentProfileRequest invalid = new StudentProfileRequest(
				valid.personalDetails(),
				valid.educationDetails(),
				valid.learningNeeds(),
				new Availability(List.of("MONDAY"), "EVENING", "18:00", "17:00", "ONLINE"));

		assertThrows(InvalidStudentProfileException.class, () -> service.create("student-id", invalid));
	}

	@Test
	void rejectsStaleProfileUpdate() {
		service.create("student-id", validRequest());
		StudentProfileResponse updated = service.update(
				"student-id", new StudentProfileUpdateRequest(1, validRequest()));
		assertEquals(2, updated.version());

		assertThrows(
				StudentProfileConflictException.class,
				() -> service.update("student-id", new StudentProfileUpdateRequest(1, validRequest())));
	}

	@Test
	void acceptsMultipleCategoriesAndSubjects() {
		StudentProfileRequest request = validRequest();
		StudentProfileRequest.LearningNeeds learningNeeds = new StudentProfileRequest.LearningNeeds(
				null,
				null,
				"Multi-subject coaching",
				"ONLINE",
				List.of(),
				List.of(),
				List.of(
						new StudentProfileRequest.LearningArea("school-id", List.of("class-10-id", "science-id")),
						new StudentProfileRequest.LearningArea("competitive-id", List.of("exam-id"))));
		StudentProfileRequest multiArea = new StudentProfileRequest(
				request.personalDetails(), request.educationDetails(), learningNeeds, request.availability());

		StudentProfileResponse created = service.create("student-id", multiArea);

		assertEquals("DRAFT", created.profileStatus());
		assertEquals(2, created.learningNeeds().areas().size());
	}

	private StudentProfileRequest validRequest() {
		return new StudentProfileRequest(
				new PersonalDetails(
						"A Student", "student@example.com", "+911234567890", null, "Address",
						StudentProfileRequest.ProfileFor.MYSELF, null, null),
				new EducationDetails("SCHOOL", "SECONDARY", "Class 10", null, null, null, "English"),
				new LearningNeeds("school-id", "class-10-id", "Maths and Science", "ONLINE", List.of(), List.of()),
				new Availability(List.of("MONDAY", "WEDNESDAY"), "EVENING", "17:00", "18:00", "ONLINE"));
	}

	private static class FakeStudentProfileRepository implements StudentProfileRepository {
		private boolean activeCategoryPair = true;
		private String owner;
		private StudentProfileResponse profile;

		@Override
		public Optional<StudentProfileResponse> findByUserId(String userId) {
			return userId.equals(owner) ? Optional.ofNullable(profile) : Optional.empty();
		}

		@Override
		public boolean isActiveCategorySubcategory(String categoryId, String subcategoryId) {
			return activeCategoryPair;
		}

		@Override
		public boolean create(String userId, StudentProfileRequest request) {
			if (profile != null) {
				return false;
			}
			owner = userId;
			profile = response(request, "DRAFT", 1);
			return true;
		}

		@Override
		public boolean update(String userId, int expectedVersion, StudentProfileRequest request) {
			if (!userId.equals(owner) || profile == null || profile.version() != expectedVersion) {
				return false;
			}
			profile = response(request, "DRAFT", expectedVersion + 1);
			return true;
		}

		@Override
		public boolean submit(String userId, int expectedVersion) {
			if (!userId.equals(owner) || profile == null || profile.version() != expectedVersion
					|| !"DRAFT".equals(profile.profileStatus())) {
				return false;
			}
			profile = new StudentProfileResponse(
					profile.profileId(), "PENDING", expectedVersion + 1, null,
					profile.personalDetails(), profile.educationDetails(),
					profile.learningNeeds(), profile.availability());
			return true;
		}

		private StudentProfileResponse response(StudentProfileRequest request, String status, int version) {
			return new StudentProfileResponse(
					"profile-id",
					status,
					version,
					null,
					new StudentProfileResponse.PersonalDetails(
							request.personalDetails().fullName(),
							request.personalDetails().email(),
							request.personalDetails().phoneNumber(),
							request.personalDetails().alternatePhoneNumber(),
							request.personalDetails().address(),
							request.personalDetails().profileFor().name(),
							request.personalDetails().guardianName(),
							request.personalDetails().guardianPhoneNumber()),
					new StudentProfileResponse.EducationDetails(
							request.educationDetails().educationCategory(),
							request.educationDetails().educationLevel(),
							request.educationDetails().classGrade(),
							request.educationDetails().degree(),
							request.educationDetails().branch(),
							request.educationDetails().currentYearSemester(),
							request.educationDetails().preferredLanguage()),
					new StudentProfileResponse.LearningNeeds(
							request.learningNeeds().categoryId(),
							request.learningNeeds().subcategoryId(),
							request.learningNeeds().description(),
							request.learningNeeds().preferredLearningMode(),
							request.learningNeeds().jobPreparationInterests(),
							request.learningNeeds().sportsAndActivities(),
							request.learningNeeds().areas()),
					new StudentProfileResponse.Availability(
							request.availability().preferredDays(),
							request.availability().preferredSession(),
							request.availability().startTime(),
							request.availability().endTime(),
							request.availability().learningMode()));
		}
	}
}
