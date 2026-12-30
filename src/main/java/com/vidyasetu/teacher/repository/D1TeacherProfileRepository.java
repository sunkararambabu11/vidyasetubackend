package com.vidyasetu.teacher.repository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Repository;

import com.vidyasetu.cloudflare.CloudflareD1Client;
import com.vidyasetu.cloudflare.D1BatchStatement;
import com.vidyasetu.catalog.repository.CatalogRepository;
import com.vidyasetu.teacher.dto.TeacherProfileRequest;
import com.vidyasetu.teacher.dto.TeacherProfileResponse;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Repository
public class D1TeacherProfileRepository implements TeacherProfileRepository {
	private static final String PROFILE_SELECT = """
			SELECT p.id AS profile_id, p.profile_status, p.version, p.rejection_reason, r.profile_json
			FROM teacher_profiles p
			JOIN teacher_profile_revisions r ON r.id = p.current_revision_id
			WHERE p.user_id = ?
			LIMIT 1
			""";

	private static final String INSERT_REVISION = """
			INSERT INTO teacher_profile_revisions (id, profile_id, revision_number, profile_status, profile_json)
			SELECT ?, ?, ?, 'DRAFT', ?
			WHERE EXISTS (
			    SELECT 1 FROM teacher_profiles
			    WHERE id = ? AND user_id = ? AND current_revision_id = ? AND version = ?
			)
			""";

	private final CloudflareD1Client d1Client;
	private final ObjectMapper objectMapper;
	private final CatalogRepository catalogRepository;

	public D1TeacherProfileRepository(
			CloudflareD1Client d1Client,
			ObjectMapper objectMapper,
			CatalogRepository catalogRepository) {
		this.d1Client = d1Client;
		this.objectMapper = objectMapper;
		this.catalogRepository = catalogRepository;
	}

	@Override
	public Optional<TeacherProfileResponse> findByUserId(String userId) {
		return d1Client.queryRows(PROFILE_SELECT, List.of(userId)).stream()
				.findFirst()
				.map(this::toResponse);
	}

	@Override
	public boolean areActiveCategorySubcategories(List<TeacherProfileRequest.TeachingArea> areas) {
		if (areas == null || areas.isEmpty()) {
			return false;
		}
		StringBuilder sql = new StringBuilder(
				"SELECT 1 AS selected FROM categories c JOIN subcategories s ON s.category_id = c.id"
						+ " WHERE c.is_active = 1 AND s.is_active = 1 AND (");
		List<Object> params = new ArrayList<>();
		int pairIndex = 0;
		for (TeacherProfileRequest.TeachingArea area : areas) {
			List<String> subcategoryIds = area.subcategoryIds();
			if (subcategoryIds == null || subcategoryIds.isEmpty()) {
				subcategoryIds = List.of(area.subcategoryId());
			}
			for (String subcategoryId : subcategoryIds) {
				if (pairIndex > 0) {
					sql.append(" OR ");
				}
				sql.append("(c.id = ? AND s.id = ?)");
				params.add(area.categoryId().trim());
				params.add(subcategoryId.trim());
				pairIndex++;
			}
		}
		sql.append(')');

		return pairIndex > 0 && d1Client.queryRows(sql.toString(), params).size() == pairIndex;
	}

	@Override
	public boolean create(String userId, TeacherProfileRequest request) {
		String profileId = UUID.randomUUID().toString();
		String revisionId = UUID.randomUUID().toString();
		List<D1BatchStatement> statements = List.of(
				new D1BatchStatement(
						"INSERT INTO teacher_profiles (id, user_id, current_revision_id, profile_status, version)"
								+ " VALUES (?, ?, ?, 'DRAFT', 1) ON CONFLICT(user_id) DO NOTHING",
						List.of(profileId, userId, revisionId)),
				new D1BatchStatement(
						INSERT_REVISION,
						revisionParameters(profileId, revisionId, 1, request, profileId, userId, revisionId, 1)));
		List<JsonNode> results = d1Client.batch(statements);
		return d1Client.batchChanges(results.get(0)) == 1
				&& d1Client.batchChanges(results.get(1)) == 1;
	}

	@Override
	public boolean update(String userId, int expectedVersion, TeacherProfileRequest request) {
		Optional<JsonNode> profile = d1Client.queryRows(
				"SELECT id FROM teacher_profiles WHERE user_id = ? LIMIT 1",
				List.of(userId)).stream().findFirst();
		if (profile.isEmpty()) {
			return false;
		}
		String profileId = text(profile.get(), "id");
		String revisionId = UUID.randomUUID().toString();
		int nextVersion = expectedVersion + 1;
		List<D1BatchStatement> statements = List.of(
				new D1BatchStatement(
						"UPDATE teacher_profiles SET current_revision_id = ?, profile_status = 'DRAFT',"
								+ " approved_revision_id = NULL, reviewed_by = NULL, reviewed_at = NULL,"
								+ " rejection_reason = NULL,"
								+ " version = version + 1, updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
								+ " WHERE user_id = ? AND version = ?",
						List.of(revisionId, userId, expectedVersion)),
				new D1BatchStatement(
						INSERT_REVISION,
						revisionParameters(profileId, revisionId, nextVersion, request,
								profileId, userId, revisionId, nextVersion)));
		List<JsonNode> results = d1Client.batch(statements);
		return d1Client.batchChanges(results.get(0)) == 1
				&& d1Client.batchChanges(results.get(1)) == 1;
	}

	@Override
	public boolean submit(String userId, int expectedVersion) {
		List<D1BatchStatement> statements = List.of(
				new D1BatchStatement(
						"UPDATE teacher_profiles SET profile_status = 'PENDING', reviewed_by = NULL,"
								+ " reviewed_at = NULL, rejection_reason = NULL, version = version + 1,"
								+ " updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
								+ " WHERE user_id = ? AND version = ? AND profile_status = 'DRAFT'"
								+ " AND EXISTS (SELECT 1 FROM teacher_profile_revisions r"
								+ " WHERE r.id = teacher_profiles.current_revision_id AND r.profile_status = 'DRAFT')",
						List.of(userId, expectedVersion)),
				new D1BatchStatement(
						"UPDATE teacher_profile_revisions SET profile_status = 'PENDING',"
								+ " updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
								+ " WHERE id = (SELECT current_revision_id FROM teacher_profiles"
								+ " WHERE user_id = ? AND version = ? AND profile_status = 'PENDING')"
								+ " AND profile_status = 'DRAFT'",
						List.of(userId, expectedVersion + 1)));
		List<JsonNode> results = d1Client.batch(statements);
		return d1Client.batchChanges(results.get(0)) == 1
				&& d1Client.batchChanges(results.get(1)) == 1;
	}

	private List<Object> revisionParameters(
			String profileId,
			String revisionId,
			int revisionNumber,
			TeacherProfileRequest request,
			String guardedProfileId,
			String userId,
			String guardedRevisionId,
			int guardedVersion) {
		List<Object> params = new ArrayList<>(Arrays.asList(
				revisionId,
				profileId,
				revisionNumber,
				writeJson(request),
				guardedProfileId,
				userId,
				guardedRevisionId,
				guardedVersion));
		return params;
	}

	private TeacherProfileResponse toResponse(JsonNode row) {
		TeacherProfileRequest request;
		try {
			request = objectMapper.readValue(text(row, "profile_json"), TeacherProfileRequest.class);
		} catch (RuntimeException exception) {
			throw new IllegalStateException("Could not read the stored teacher profile.", exception);
		}
		List<TeacherProfileRequest.TeachingArea> enrichedAreas = request.teachingExpertise().areas().stream()
				.map(this::enrichTeachingArea)
				.toList();
		TeacherProfileRequest.TeachingExpertise teachingExpertise =
				new TeacherProfileRequest.TeachingExpertise(
						enrichedAreas,
						request.teachingExpertise().teachingMode());
		return new TeacherProfileResponse(
				text(row, "profile_id"),
				text(row, "profile_status"),
				row.path("version").asInt(),
				nullableText(row, "rejection_reason"),
				request.personalDetails(),
				request.educationDetails(),
				teachingExpertise,
				request.availability());
	}

	private TeacherProfileRequest.TeachingArea enrichTeachingArea(
			TeacherProfileRequest.TeachingArea area) {
		List<String> subcategoryIds = area.subcategoryIds();
		if (subcategoryIds == null || subcategoryIds.isEmpty()) {
			subcategoryIds = List.of(area.subcategoryId());
		}
		String categoryName = catalogRepository.findCategoryById(area.categoryId())
				.map(category -> category.name())
				.orElse(null);
		List<String> subcategoryNames = subcategoryIds.stream()
				.map(id -> catalogRepository.findSubcategoryById(id)
						.map(subcategory -> subcategory.name())
						.orElse(null))
				.toList();
		String subcategoryName = subcategoryNames.isEmpty() ? null : subcategoryNames.get(0);
		return new TeacherProfileRequest.TeachingArea(
				area.categoryId(),
				area.subcategoryId(),
				area.description(),
				area.experienceYears(),
				area.classGrades(),
				area.degreeCourses(),
				area.degreeBranches(),
				subcategoryIds,
				categoryName,
				subcategoryName,
				subcategoryNames);
	}

	private String writeJson(TeacherProfileRequest request) {
		try {
			return objectMapper.writeValueAsString(request);
		} catch (RuntimeException exception) {
			throw new IllegalStateException("Could not encode the teacher profile.", exception);
		}
	}

	private String text(JsonNode row, String name) {
		String value = nullableText(row, name);
		if (value == null) {
			throw new IllegalStateException("Cloudflare D1 teacher profile is missing " + name + ".");
		}
		return value;
	}

	private String nullableText(JsonNode row, String name) {
		JsonNode value = row.get(name);
		return value == null || value.isNull() ? null : value.asString();
	}
}
