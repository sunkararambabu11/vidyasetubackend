package com.vidyasetu.student.service;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.vidyasetu.student.dto.StudentProfileRequest;
import com.vidyasetu.student.dto.StudentProfileResponse;
import com.vidyasetu.student.dto.StudentProfileSubmitRequest;
import com.vidyasetu.student.dto.StudentProfileUpdateRequest;
import com.vidyasetu.student.repository.StudentProfileRepository;
import com.vidyasetu.student.service.StudentProfileExceptions.InvalidStudentProfileException;
import com.vidyasetu.student.service.StudentProfileExceptions.StudentProfileConflictException;
import com.vidyasetu.student.service.StudentProfileExceptions.StudentProfileNotFoundException;

@Service
public class StudentProfileService {
	private final StudentProfileRepository studentProfileRepository;

	public StudentProfileService(StudentProfileRepository studentProfileRepository) {
		this.studentProfileRepository = studentProfileRepository;
	}

	public StudentProfileResponse create(String userId, StudentProfileRequest request) {
		validateProfile(request);
		if (!validateLearningAreas(request)) {
			throw new InvalidStudentProfileException(
					"Selected subcategory must belong to an active category and both must be active.");
		}
		if (!studentProfileRepository.create(userId, request)) {
			throw new StudentProfileConflictException("A student profile already exists for this account.");
		}
		return getByUserId(userId);
	}

	public StudentProfileResponse getByUserId(String userId) {
		return studentProfileRepository.findByUserId(userId)
				.orElseThrow(StudentProfileNotFoundException::new);
	}

	public StudentProfileResponse update(String userId, StudentProfileUpdateRequest request) {
		StudentProfileResponse current = getByUserId(userId);
		if (current.version() != request.expectedVersion()) {
			throw new StudentProfileConflictException(
					"Student profile changed since it was loaded; retrieve the latest version and retry.");
		}
		validateProfile(request.profile());
		if (!validateLearningAreas(request.profile())) {
			throw new InvalidStudentProfileException(
					"Selected subcategory must belong to an active category and both must be active.");
		}
		if (!studentProfileRepository.update(userId, request.expectedVersion(), request.profile())) {
			throw new StudentProfileConflictException(
					"Student profile changed during update; retrieve the latest version and retry.");
		}
		return getByUserId(userId);
	}

	public StudentProfileResponse submit(String userId, StudentProfileSubmitRequest request) {
		StudentProfileResponse current = getByUserId(userId);
		if (current.version() != request.expectedVersion()) {
			throw new StudentProfileConflictException(
					"Student profile changed since it was loaded; retrieve the latest version and retry.");
		}
		if (!"DRAFT".equals(current.profileStatus())) {
			throw new StudentProfileConflictException("Only a draft profile can be submitted.");
		}
		if (!studentProfileRepository.submit(userId, request.expectedVersion())) {
			throw new StudentProfileConflictException(
					"Student profile changed during submission; retrieve the latest version and retry.");
		}
		return getByUserId(userId);
	}

	private void validateProfile(StudentProfileRequest request) {
		if (request.personalDetails().profileFor() == StudentProfileRequest.ProfileFor.MY_CHILD
				&& (isBlank(request.personalDetails().guardianName())
						|| isBlank(request.personalDetails().guardianPhoneNumber()))) {
			throw new InvalidStudentProfileException(
					"Guardian name and phone number are required when the profile is for a child.");
		}
		if (request.personalDetails().profileFor() == StudentProfileRequest.ProfileFor.MYSELF
				&& (!isBlank(request.personalDetails().guardianName())
						|| !isBlank(request.personalDetails().guardianPhoneNumber()))) {
			throw new InvalidStudentProfileException(
					"Guardian details must only be provided when the profile is for a child.");
		}
		LocalTime startTime = parseTime(request.availability().startTime(), "startTime");
		LocalTime endTime = parseTime(request.availability().endTime(), "endTime");
		if (!startTime.isBefore(endTime)) {
			throw new InvalidStudentProfileException("startTime must be earlier than endTime.");
		}
	}

	private boolean validateLearningAreas(StudentProfileRequest request) {
		StudentProfileRequest.LearningNeeds learning = request.learningNeeds();
		List<StudentProfileRequest.LearningArea> areas = learning.areas();
		if (areas == null || areas.isEmpty()) {
			areas = List.of(new StudentProfileRequest.LearningArea(
					learning.categoryId(), List.of(learning.subcategoryId())));
		}

		Set<String> seenPairs = new HashSet<>();
		for (StudentProfileRequest.LearningArea area : areas) {
			if (area.categoryId() == null || area.categoryId().isBlank()
					|| area.subcategoryIds() == null || area.subcategoryIds().isEmpty()) {
				throw new InvalidStudentProfileException(
						"Each learning area must contain a categoryId and at least one subcategoryId.");
			}
			for (String subcategoryId : area.subcategoryIds()) {
				String pair = area.categoryId().trim() + "\u0000" + subcategoryId.trim();
				if (!seenPairs.add(pair)) {
					throw new InvalidStudentProfileException(
							"Learning needs must not contain duplicate category and subcategory pairs.");
				}
				if (!studentProfileRepository.isActiveCategorySubcategory(
						area.categoryId(), subcategoryId)) {
					return false;
				}
			}
		}
		return true;
	}

	private LocalTime parseTime(String value, String field) {
		try {
			return LocalTime.parse(value);
		} catch (DateTimeParseException exception) {
			throw new InvalidStudentProfileException(field + " must use 24-hour HH:mm format.");
		}
	}

	private boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
