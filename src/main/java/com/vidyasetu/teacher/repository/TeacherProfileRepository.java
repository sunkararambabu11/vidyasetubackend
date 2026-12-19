package com.vidyasetu.teacher.repository;

import java.util.List;
import java.util.Optional;

import com.vidyasetu.teacher.dto.TeacherProfileRequest;
import com.vidyasetu.teacher.dto.TeacherProfileResponse;

public interface TeacherProfileRepository {
	Optional<TeacherProfileResponse> findByUserId(String userId);

	boolean areActiveCategorySubcategories(List<TeacherProfileRequest.TeachingArea> areas);

	boolean create(String userId, TeacherProfileRequest request);

	boolean update(String userId, int expectedVersion, TeacherProfileRequest request);

	boolean submit(String userId, int expectedVersion);
}
