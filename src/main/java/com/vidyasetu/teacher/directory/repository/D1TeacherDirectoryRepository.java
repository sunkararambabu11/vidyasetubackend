package com.vidyasetu.teacher.directory.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.vidyasetu.catalog.repository.CatalogRepository;
import com.vidyasetu.cloudflare.CloudflareD1Client;
import com.vidyasetu.teacher.directory.dto.TeacherDirectoryDetails;
import com.vidyasetu.teacher.directory.dto.TeacherDirectorySummary;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.Availability;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.EducationDetails;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.TeachingArea;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.TeachingExpertise;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Repository
public class D1TeacherDirectoryRepository implements TeacherDirectoryRepository {
	private static final String APPROVED_TEACHER_BASE = """
			FROM teacher_profiles p
			JOIN teacher_profile_revisions r ON r.id = p.approved_revision_id
			WHERE p.profile_status = 'APPROVED'
			  AND p.approved_revision_id IS NOT NULL
			""";

	private final CloudflareD1Client d1Client;
	private final ObjectMapper objectMapper;
	private final CatalogRepository catalogRepository;

	public D1TeacherDirectoryRepository(
			CloudflareD1Client d1Client,
			ObjectMapper objectMapper,
			CatalogRepository catalogRepository) {
		this.d1Client = d1Client;
		this.objectMapper = objectMapper;
		this.catalogRepository = catalogRepository;
	}

	@Override
	public List<TeacherDirectorySummary> findApprovedTeachers(int limit, int offset) {
		String sql = """
				SELECT p.id AS profile_id,
				       json_extract(r.profile_json, '$.personalDetails.fullName') AS full_name,
				       json_extract(r.profile_json, '$.educationDetails.highestQualification') AS highest_qualification,
				       json_extract(r.profile_json, '$.educationDetails.specialization') AS specialization,
				       json_extract(r.profile_json, '$.teachingExpertise') AS teaching_expertise_json,
				       COALESCE((SELECT ROUND(AVG(rv.rating), 1) FROM teacher_reviews rv
				                 WHERE rv.teacher_profile_id = p.id), 0) AS average_rating,
				       (SELECT COUNT(*) FROM teacher_reviews rv WHERE rv.teacher_profile_id = p.id) AS review_count
				""" + APPROVED_TEACHER_BASE
				+ " ORDER BY p.updated_at DESC, p.id LIMIT ? OFFSET ?";
		List<JsonNode> rows = d1Client.queryRows(sql, List.of(limit, offset));
		List<TeacherDirectorySummary> summaries = new ArrayList<>();
		for (JsonNode row : rows) {
			summaries.add(new TeacherDirectorySummary(
					text(row, "profile_id"),
					text(row, "full_name"),
					text(row, "highest_qualification"),
					text(row, "specialization"),
					enrichTeachingExpertise(
							readJson(text(row, "teaching_expertise_json"), TeachingExpertise.class)),
					row.path("average_rating").asDouble(),
					row.path("review_count").asInt()));
		}
		return List.copyOf(summaries);
	}

	@Override
	public Optional<TeacherDirectoryDetails> findApprovedTeacher(String profileId) {
		String sql = """
				SELECT p.id AS profile_id,
				       json_extract(r.profile_json, '$.personalDetails.fullName') AS full_name,
				       json_extract(r.profile_json, '$.educationDetails') AS education_details_json,
				       json_extract(r.profile_json, '$.teachingExpertise') AS teaching_expertise_json,
				       json_extract(r.profile_json, '$.availability') AS availability_json,
				       COALESCE((SELECT ROUND(AVG(rv.rating), 1) FROM teacher_reviews rv
				                 WHERE rv.teacher_profile_id = p.id), 0) AS average_rating,
				       (SELECT COUNT(*) FROM teacher_reviews rv WHERE rv.teacher_profile_id = p.id) AS review_count
				""" + APPROVED_TEACHER_BASE
				+ " AND p.id = ? LIMIT 1";
		return d1Client.queryRows(sql, List.of(profileId)).stream()
				.findFirst()
				.map(row -> new TeacherDirectoryDetails(
						text(row, "profile_id"),
						text(row, "full_name"),
						readJson(text(row, "education_details_json"), EducationDetails.class),
						enrichTeachingExpertise(
								readJson(text(row, "teaching_expertise_json"), TeachingExpertise.class)),
						readJson(text(row, "availability_json"), Availability.class),
						row.path("average_rating").asDouble(),
						row.path("review_count").asInt()));
	}

	private <T> T readJson(String value, Class<T> type) {
		try {
			return objectMapper.readValue(value, type);
		} catch (RuntimeException exception) {
			throw new IllegalStateException("Could not read the approved teacher profile.", exception);
		}
	}

	private TeachingExpertise enrichTeachingExpertise(TeachingExpertise expertise) {
		if (expertise == null || expertise.areas() == null) {
			return expertise;
		}
		List<TeachingArea> enrichedAreas = expertise.areas().stream()
				.map(this::enrichTeachingArea)
				.toList();
		return new TeachingExpertise(enrichedAreas, expertise.teachingMode());
	}

	private TeachingArea enrichTeachingArea(TeachingArea area) {
		List<String> subcategoryIds = area.subcategoryIds();
		if (subcategoryIds == null || subcategoryIds.isEmpty()) {
			subcategoryIds = area.subcategoryId() == null
					? List.of()
					: List.of(area.subcategoryId());
		}

		String categoryName = catalogRepository.findCategoryById(area.categoryId())
				.map(category -> category.name())
				.orElse(null);
		List<String> subcategoryNames = subcategoryIds.stream()
				.map(id -> catalogRepository.findSubcategoryById(id)
						.map(subcategory -> subcategory.name())
						.orElse(null))
				.filter(name -> name != null && !name.isBlank())
				.toList();
		String subcategoryName = subcategoryNames.isEmpty() ? null : subcategoryNames.get(0);

		return new TeachingArea(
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

	private String text(JsonNode row, String name) {
		JsonNode value = row.get(name);
		if (value == null || value.isNull()) {
			throw new IllegalStateException("Cloudflare D1 teacher directory result is missing " + name + ".");
		}
		return value.asString();
	}
}
