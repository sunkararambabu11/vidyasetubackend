package com.vidyasetu.student.repository;

import java.util.Optional;

import com.vidyasetu.student.dto.StudentProfileRequest;
import com.vidyasetu.student.dto.StudentProfileResponse;

public interface StudentProfileRepository {
	Optional<StudentProfileResponse> findByUserId(String userId);

	boolean isActiveCategorySubcategory(String categoryId, String subcategoryId);

	boolean create(String userId, StudentProfileRequest request);

	boolean update(String userId, int expectedVersion, StudentProfileRequest request);

	boolean submit(String userId, int expectedVersion);
}
