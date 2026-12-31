package com.vidyasetu.student.repository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Repository;

import com.vidyasetu.cloudflare.CloudflareD1Client;
import com.vidyasetu.cloudflare.D1BatchStatement;
import com.vidyasetu.cloudflare.D1ApiException;
import com.vidyasetu.catalog.repository.CatalogRepository;
import com.vidyasetu.student.dto.StudentProfileRequest;
import com.vidyasetu.student.dto.StudentProfileResponse;
import com.vidyasetu.student.dto.StudentProfileResponse.Availability;
import com.vidyasetu.student.dto.StudentProfileResponse.EducationDetails;
import com.vidyasetu.student.dto.StudentProfileResponse.LearningNeeds;
import com.vidyasetu.student.dto.StudentProfileResponse.PersonalDetails;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.web.client.RestClientException;

@Repository
public class D1StudentProfileRepository implements StudentProfileRepository {
	private static final String PROFILE_SELECT = """
			SELECT p.id AS profile_id, p.profile_status, p.version, p.rejection_reason,
			       r.full_name, r.email, r.phone_number, r.alternate_phone_number, r.address,
			       r.profile_for, r.guardian_name, r.guardian_phone_number,
			       r.education_category, r.education_level, r.class_grade, r.degree, r.branch,
			       r.current_year_semester, r.preferred_language, r.category_id, r.subcategory_id,
			       r.learning_description, r.preferred_learning_mode,
			       r.learning_areas_json,
			       r.job_preparation_interests_json, r.sports_activities_json,
			       r.preferred_days_json, r.preferred_session, r.start_time, r.end_time, r.learning_mode
			FROM student_profiles p
			JOIN student_profile_revisions r ON r.id = p.current_revision_id
			WHERE p.user_id = ?
			LIMIT 1
			""";

	private static final String LEGACY_PROFILE_SELECT = """
			SELECT p.id AS profile_id, p.profile_status, p.version, p.rejection_reason,
			       r.full_name, r.email, r.phone_number, r.alternate_phone_number, r.address,
			       r.profile_for, r.guardian_name, r.guardian_phone_number,
			       r.education_category, r.education_level, r.class_grade, r.degree, r.branch,
			       r.current_year_semester, r.preferred_language, r.category_id, r.subcategory_id,
			       r.learning_description, r.preferred_learning_mode,
			       r.job_preparation_interests_json, r.sports_activities_json,
			       r.preferred_days_json, r.preferred_session, r.start_time, r.end_time, r.learning_mode
			FROM student_profiles p
			JOIN student_profile_revisions r ON r.id = p.current_revision_id
			WHERE p.user_id = ?
			LIMIT 1
			""";

	private static final String INSERT_REVISION = """
			INSERT INTO student_profile_revisions (
			    id, profile_id, revision_number, profile_status,
			    full_name, email, phone_number, alternate_phone_number, address, profile_for,
			    guardian_name, guardian_phone_number, education_category, education_level,
			    class_grade, degree, branch, current_year_semester, preferred_language,
			    category_id, subcategory_id, learning_description, preferred_learning_mode, learning_areas_json,
			    job_preparation_interests_json, sports_activities_json, preferred_days_json,
			    preferred_session, start_time, end_time, learning_mode
			)
			SELECT ?, ?, ?, 'DRAFT', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
			       ?, ?, ?, ?, ?, ?, ?, ?
			WHERE EXISTS (
			    SELECT 1 FROM student_profiles
			    WHERE id = ? AND user_id = ? AND current_revision_id = ? AND version = ?
			)
			""";

	private static final String LEGACY_INSERT_REVISION = """
			INSERT INTO student_profile_revisions (
			    id, profile_id, revision_number, profile_status,
			    full_name, email, phone_number, alternate_phone_number, address, profile_for,
			    guardian_name, guardian_phone_number, education_category, education_level,
			    class_grade, degree, branch, current_year_semester, preferred_language,
			    category_id, subcategory_id, learning_description, preferred_learning_mode,
			    job_preparation_interests_json, sports_activities_json, preferred_days_json,
			    preferred_session, start_time, end_time, learning_mode
			)
			SELECT ?, ?, ?, 'DRAFT', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
			       ?, ?, ?, ?, ?, ?, ?
			WHERE EXISTS (
			    SELECT 1 FROM student_profiles
			    WHERE id = ? AND user_id = ? AND current_revision_id = ? AND version = ?
			)
			""";

	private final CloudflareD1Client d1Client;
	private final ObjectMapper objectMapper;
	private final CatalogRepository catalogRepository;

	public D1StudentProfileRepository(
			CloudflareD1Client d1Client,
			ObjectMapper objectMapper,
			CatalogRepository catalogRepository) {
		this.d1Client = d1Client;
		this.objectMapper = objectMapper;
		this.catalogRepository = catalogRepository;
	}

	@Override
	public Optional<StudentProfileResponse> findByUserId(String userId) {
		try {
			return d1Client.queryRows(PROFILE_SELECT, List.of(userId)).stream()
					.findFirst()
					.map(this::toResponse);
		} catch (D1ApiException | RestClientException exception) {
			// Supports databases that have not yet applied the learning_areas_json migration.
			return d1Client.queryRows(LEGACY_PROFILE_SELECT, List.of(userId)).stream()
					.findFirst()
					.map(this::toResponse);
		}
	}

	@Override
	public boolean isActiveCategorySubcategory(String categoryId, String subcategoryId) {
		return !d1Client.queryRows(
				"SELECT 1 AS selected FROM categories c"
						+ " JOIN subcategories s ON s.category_id = c.id"
						+ " WHERE c.id = ? AND s.id = ? AND c.is_active = 1 AND s.is_active = 1 LIMIT 1",
				List.of(categoryId, subcategoryId)).isEmpty();
	}

	@Override
	public boolean create(String userId, StudentProfileRequest request) {
		String profileId = UUID.randomUUID().toString();
		String revisionId = UUID.randomUUID().toString();
		List<D1BatchStatement> statements = List.of(
				new D1BatchStatement(
						"INSERT INTO student_profiles (id, user_id, current_revision_id, profile_status, version)"
								+ " VALUES (?, ?, ?, 'DRAFT', 1) ON CONFLICT(user_id) DO NOTHING",
						List.of(profileId, userId, revisionId)),
				new D1BatchStatement(
						insertRevisionSql(),
						revisionParameters(profileId, revisionId, 1, request, profileId, userId, revisionId, 1)));
		try {
			List<JsonNode> results = d1Client.batch(statements);
			return d1Client.batchChanges(results.get(0)) == 1
					&& d1Client.batchChanges(results.get(1)) == 1;
		} catch (D1ApiException | RestClientException exception) {
			List<D1BatchStatement> legacyStatements = List.of(
					new D1BatchStatement(
							"INSERT INTO student_profiles (id, user_id, current_revision_id, profile_status, version)"
									+ " VALUES (?, ?, ?, 'DRAFT', 1) ON CONFLICT(user_id) DO NOTHING",
							List.of(profileId, userId, revisionId)),
					new D1BatchStatement(
							LEGACY_INSERT_REVISION,
							legacyRevisionParameters(profileId, revisionId, 1, request,
									profileId, userId, revisionId, 1)));
			List<JsonNode> legacyResults = d1Client.batch(legacyStatements);
			return d1Client.batchChanges(legacyResults.get(0)) == 1
					&& d1Client.batchChanges(legacyResults.get(1)) == 1;
		}
	}

	@Override
	public boolean update(String userId, int expectedVersion, StudentProfileRequest request) {
		Optional<JsonNode> profile = d1Client.queryRows(
				"SELECT id FROM student_profiles WHERE user_id = ? LIMIT 1",
				List.of(userId)).stream().findFirst();
		if (profile.isEmpty()) {
			return false;
		}
		String profileId = text(profile.get(), "id");
		String revisionId = UUID.randomUUID().toString();
		int nextVersion = expectedVersion + 1;
		List<D1BatchStatement> statements = List.of(
				new D1BatchStatement(
						"UPDATE student_profiles SET current_revision_id = ?, profile_status = 'DRAFT',"
								+ " approved_revision_id = NULL, reviewed_by = NULL, reviewed_at = NULL,"
								+ " rejection_reason = NULL,"
								+ " version = version + 1, updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
								+ " WHERE user_id = ? AND version = ?",
						List.of(revisionId, userId, expectedVersion)),
				new D1BatchStatement(
						insertRevisionSql(),
						revisionParameters(profileId, revisionId, nextVersion, request,
								profileId, userId, revisionId, nextVersion)));
		try {
			List<JsonNode> results = d1Client.batch(statements);
			return d1Client.batchChanges(results.get(0)) == 1
					&& d1Client.batchChanges(results.get(1)) == 1;
		} catch (D1ApiException | RestClientException exception) {
			List<D1BatchStatement> legacyStatements = List.of(
					new D1BatchStatement(
							"UPDATE student_profiles SET current_revision_id = ?, profile_status = 'DRAFT',"
									+ " approved_revision_id = NULL, reviewed_by = NULL, reviewed_at = NULL,"
									+ " rejection_reason = NULL,"
									+ " version = version + 1, updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
									+ " WHERE user_id = ? AND version = ?",
							List.of(revisionId, userId, expectedVersion)),
					new D1BatchStatement(
							LEGACY_INSERT_REVISION,
							legacyRevisionParameters(profileId, revisionId, nextVersion, request,
									profileId, userId, revisionId, nextVersion)));
			List<JsonNode> legacyResults = d1Client.batch(legacyStatements);
			return d1Client.batchChanges(legacyResults.get(0)) == 1
					&& d1Client.batchChanges(legacyResults.get(1)) == 1;
		}
	}

	@Override
	public boolean submit(String userId, int expectedVersion) {
		List<D1BatchStatement> statements = List.of(
				new D1BatchStatement(
						"UPDATE student_profiles SET profile_status = 'PENDING', reviewed_by = NULL,"
								+ " reviewed_at = NULL, rejection_reason = NULL, version = version + 1,"
								+ " updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
								+ " WHERE user_id = ? AND version = ? AND profile_status = 'DRAFT'",
						List.of(userId, expectedVersion)),
				new D1BatchStatement(
						"UPDATE student_profile_revisions SET profile_status = 'PENDING',"
								+ " updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
								+ " WHERE id = (SELECT current_revision_id FROM student_profiles"
								+ " WHERE user_id = ? AND version = ? AND profile_status = 'PENDING')"
								+ " AND profile_status = 'DRAFT'",
						List.of(userId, expectedVersion + 1)));
		List<JsonNode> results = d1Client.batch(statements);
		return d1Client.batchChanges(results.get(0)) == 1
				&& d1Client.batchChanges(results.get(1)) == 1;
	}

	private String insertRevisionSql() {
		return INSERT_REVISION;
	}

	private List<Object> revisionParameters(
			String profileId,
			String revisionId,
			int revisionNumber,
			StudentProfileRequest request,
			String guardedProfileId,
			String userId,
			String guardedRevisionId,
			int guardedVersion) {
		StudentProfileRequest.PersonalDetails personal = request.personalDetails();
		StudentProfileRequest.EducationDetails education = request.educationDetails();
		StudentProfileRequest.LearningNeeds learning = request.learningNeeds();
		StudentProfileRequest.Availability availability = request.availability();
		List<StudentProfileRequest.LearningArea> learningAreas = learning.areas();
		if (learningAreas == null || learningAreas.isEmpty()) {
			learningAreas = List.of(new StudentProfileRequest.LearningArea(
					learning.categoryId(), List.of(learning.subcategoryId())));
		}
		StudentProfileRequest.LearningArea firstArea = learningAreas.get(0);
		String firstSubcategoryId = firstArea.subcategoryIds().get(0);

		List<Object> params = new ArrayList<>(Arrays.asList(
				revisionId,
				profileId,
				revisionNumber,
				personal.fullName().trim(),
				personal.email().trim().toLowerCase(java.util.Locale.ROOT),
				personal.phoneNumber().trim(),
				blankToNull(personal.alternatePhoneNumber()),
				personal.address().trim(),
				personal.profileFor().name(),
				blankToNull(personal.guardianName()),
				blankToNull(personal.guardianPhoneNumber()),
				education.educationCategory().trim(),
				education.educationLevel().trim(),
				blankToNull(education.classGrade()),
				blankToNull(education.degree()),
				blankToNull(education.branch()),
				blankToNull(education.currentYearSemester()),
				education.preferredLanguage().trim(),
				firstArea.categoryId().trim(),
				firstSubcategoryId.trim(),
				learning.description().trim(),
				learning.preferredLearningMode().trim(),
				writeLearningAreasJson(learningAreas),
				writeJson(learning.jobPreparationInterests()),
				writeJson(learning.sportsAndActivities()),
				writeJson(availability.preferredDays()),
				availability.preferredSession().trim(),
				availability.startTime(),
				availability.endTime(),
				availability.learningMode().trim()));
		params.add(guardedProfileId);
		params.add(userId);
		params.add(guardedRevisionId);
		params.add(guardedVersion);
		return params;
	}

	private List<Object> legacyRevisionParameters(
			String profileId,
			String revisionId,
			int revisionNumber,
			StudentProfileRequest request,
			String guardedProfileId,
			String userId,
			String guardedRevisionId,
			int guardedVersion) {
		StudentProfileRequest.PersonalDetails personal = request.personalDetails();
		StudentProfileRequest.EducationDetails education = request.educationDetails();
		StudentProfileRequest.LearningNeeds learning = request.learningNeeds();
		StudentProfileRequest.Availability availability = request.availability();
		List<StudentProfileRequest.LearningArea> learningAreas = learning.areas();
		if (learningAreas == null || learningAreas.isEmpty()) {
			learningAreas = List.of(new StudentProfileRequest.LearningArea(
					learning.categoryId(), List.of(learning.subcategoryId())));
		}
		StudentProfileRequest.LearningArea firstArea = learningAreas.get(0);
		String firstSubcategoryId = firstArea.subcategoryIds().get(0);

		List<Object> params = new ArrayList<>(Arrays.asList(
				revisionId,
				profileId,
				revisionNumber,
				personal.fullName().trim(),
				personal.email().trim().toLowerCase(java.util.Locale.ROOT),
				personal.phoneNumber().trim(),
				blankToNull(personal.alternatePhoneNumber()),
				personal.address().trim(),
				personal.profileFor().name(),
				blankToNull(personal.guardianName()),
				blankToNull(personal.guardianPhoneNumber()),
				education.educationCategory().trim(),
				education.educationLevel().trim(),
				blankToNull(education.classGrade()),
				blankToNull(education.degree()),
				blankToNull(education.branch()),
				blankToNull(education.currentYearSemester()),
				education.preferredLanguage().trim(),
				firstArea.categoryId().trim(),
				firstSubcategoryId.trim(),
				learning.description().trim(),
				learning.preferredLearningMode().trim(),
				writeJson(learning.jobPreparationInterests()),
				writeJson(learning.sportsAndActivities()),
				writeJson(availability.preferredDays()),
				availability.preferredSession().trim(),
				availability.startTime(),
				availability.endTime(),
				availability.learningMode().trim()));
		params.add(guardedProfileId);
		params.add(userId);
		params.add(guardedRevisionId);
		params.add(guardedVersion);
		return params;
	}

	private StudentProfileResponse toResponse(JsonNode row) {
		List<StudentProfileRequest.LearningArea> learningAreas = readLearningAreas(row);
		List<StudentProfileRequest.LearningArea> enrichedLearningAreas = learningAreas.stream()
				.map(this::enrichLearningArea)
				.toList();
		StudentProfileRequest.LearningArea firstArea = enrichedLearningAreas.isEmpty()
				? null
				: enrichedLearningAreas.get(0);
		String categoryName = firstArea == null ? null : firstArea.categoryName();
		String subcategoryName = firstArea == null ? null : firstArea.subcategoryName();
		return new StudentProfileResponse(
				text(row, "profile_id"),
				text(row, "profile_status"),
				row.path("version").asInt(),
				nullableText(row, "rejection_reason"),
				new PersonalDetails(
						text(row, "full_name"),
						text(row, "email"),
						text(row, "phone_number"),
						nullableText(row, "alternate_phone_number"),
						text(row, "address"),
						text(row, "profile_for"),
						nullableText(row, "guardian_name"),
						nullableText(row, "guardian_phone_number")),
				new EducationDetails(
						text(row, "education_category"),
						text(row, "education_level"),
						nullableText(row, "class_grade"),
						nullableText(row, "degree"),
						nullableText(row, "branch"),
						nullableText(row, "current_year_semester"),
						text(row, "preferred_language")),
				new LearningNeeds(
						text(row, "category_id"),
						text(row, "subcategory_id"),
						text(row, "learning_description"),
						text(row, "preferred_learning_mode"),
						readJsonList(text(row, "job_preparation_interests_json")),
						readJsonList(text(row, "sports_activities_json")),
						enrichedLearningAreas,
						categoryName,
						subcategoryName),
				new Availability(
						readJsonList(text(row, "preferred_days_json")),
						text(row, "preferred_session"),
						text(row, "start_time"),
						text(row, "end_time"),
						text(row, "learning_mode")));
	}

	private String writeJson(List<String> value) {
		try {
			return objectMapper.writeValueAsString(value == null ? List.of() : value);
		} catch (RuntimeException exception) {
			throw new IllegalStateException("Could not encode student profile list data.", exception);
		}
	}

	private String writeLearningAreasJson(List<StudentProfileRequest.LearningArea> areas) {
		try {
			return objectMapper.writeValueAsString(areas);
		} catch (RuntimeException exception) {
			throw new IllegalStateException("Could not encode student profile learning areas.", exception);
		}
	}

	private StudentProfileRequest.LearningArea enrichLearningArea(
			StudentProfileRequest.LearningArea area) {
		String categoryName = catalogRepository.findCategoryById(area.categoryId())
				.map(category -> category.name())
				.orElse(null);
		List<String> subcategoryNames = area.subcategoryIds().stream()
				.map(id -> catalogRepository.findSubcategoryById(id)
						.map(subcategory -> subcategory.name())
						.orElse(null))
				.toList();
		String subcategoryName = subcategoryNames.isEmpty() ? null : subcategoryNames.get(0);
		if (subcategoryName != null && subcategoryName.isBlank()) {
			subcategoryName = null;
		}
		return new StudentProfileRequest.LearningArea(
				area.categoryId(),
				area.subcategoryIds(),
				categoryName,
				subcategoryName,
				subcategoryNames);
	}

	private List<StudentProfileRequest.LearningArea> readLearningAreas(JsonNode row) {
		String value = nullableText(row, "learning_areas_json");
		if (value == null || value.isBlank()) {
			String categoryId = text(row, "category_id");
			String subcategoryId = text(row, "subcategory_id");
			return List.of(new StudentProfileRequest.LearningArea(
					categoryId, List.of(subcategoryId)));
		}
		try {
			List<StudentProfileRequest.LearningArea> areas = objectMapper.readValue(value,
					objectMapper.getTypeFactory().constructCollectionType(
							List.class, StudentProfileRequest.LearningArea.class));
			if (areas == null || areas.isEmpty()) {
				String categoryId = text(row, "category_id");
				String subcategoryId = text(row, "subcategory_id");
				return List.of(new StudentProfileRequest.LearningArea(
						categoryId, List.of(subcategoryId)));
			}
			return List.copyOf(areas);
		} catch (RuntimeException exception) {
			throw new IllegalStateException("Could not read stored student profile learning areas.", exception);
		}
	}

	private List<String> readJsonList(String value) {
		try {
			JsonNode array = objectMapper.readTree(value);
			if (array == null || !array.isArray()) {
				throw new IllegalStateException("Stored student profile list data is not a JSON array.");
			}
			List<String> items = new ArrayList<>();
			array.forEach(item -> items.add(item.asString()));
			return List.copyOf(items);
		} catch (RuntimeException exception) {
			throw new IllegalStateException("Could not read stored student profile list data.", exception);
		}
	}

	private String text(JsonNode row, String name) {
		String value = nullableText(row, name);
		if (value == null) {
			throw new IllegalStateException("Cloudflare D1 student profile is missing " + name + ".");
		}
		return value;
	}

	private String nullableText(JsonNode row, String name) {
		JsonNode value = row.get(name);
		return value == null || value.isNull() ? null : value.asString();
	}

	private String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
