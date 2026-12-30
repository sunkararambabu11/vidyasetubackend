package com.vidyasetu.student.repository;

import java.util.Optional;
import java.util.List;

import com.vidyasetu.student.dto.StudentProfileRequest;
import com.vidyasetu.student.dto.StudentProfileResponse;

public interface StudentProfileRepository {
	Optional<StudentProfileResponse> findByUserId(String userId);

	boolean isActiveCategorySubcategory(String categoryId, String subcategoryId);

	default boolean areActiveCategorySubcategories(List<StudentProfileRequest.LearningArea> areas) {
		if (areas == null || areas.isEmpty()) {
			return false;
		}
		for (StudentProfileRequest.LearningArea area : areas) {
			for (String subcategoryId : area.subcategoryIds()) {
				if (!isActiveCategorySubcategory(area.categoryId(), subcategoryId)) {
					return false;
				}
			}
		}
		return true;
	}

	boolean create(String userId, StudentProfileRequest request);

	boolean update(String userId, int expectedVersion, StudentProfileRequest request);

	boolean submit(String userId, int expectedVersion);
}
