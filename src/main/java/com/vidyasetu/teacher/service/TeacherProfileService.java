package com.vidyasetu.teacher.service;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.vidyasetu.student.service.StudentProfileExceptions.InvalidStudentProfileException;
import com.vidyasetu.student.service.StudentProfileExceptions.StudentProfileConflictException;
import com.vidyasetu.student.service.StudentProfileExceptions.StudentProfileNotFoundException;
import com.vidyasetu.student.dto.StudentProfileSubmitRequest;
import com.vidyasetu.teacher.dto.TeacherProfileRequest;
import com.vidyasetu.teacher.dto.TeacherProfileResponse;
import com.vidyasetu.teacher.dto.TeacherProfileUpdateRequest;
import com.vidyasetu.teacher.repository.TeacherProfileRepository;

@Service
public class TeacherProfileService {
	private final TeacherProfileRepository teacherProfileRepository;

	public TeacherProfileService(TeacherProfileRepository teacherProfileRepository) {
		this.teacherProfileRepository = teacherProfileRepository;
	}

	public TeacherProfileResponse create(String userId, TeacherProfileRequest request) {
		validateProfile(request);
		validateCatalogAreas(request);
		if (!teacherProfileRepository.create(userId, request)) {
			throw new StudentProfileConflictException("A teacher profile already exists for this account.");
		}
		return getByUserId(userId);
	}

	public TeacherProfileResponse getByUserId(String userId) {
		return teacherProfileRepository.findByUserId(userId)
				.orElseThrow(() -> new StudentProfileNotFoundException("Teacher profile was not found."));
	}

	public TeacherProfileResponse update(String userId, TeacherProfileUpdateRequest request) {
		TeacherProfileResponse current = getByUserId(userId);
		if (current.version() != request.expectedVersion()) {
			throw new StudentProfileConflictException(
					"Teacher profile changed since it was loaded; retrieve the latest version and retry.");
		}
		validateProfile(request.profile());
		validateCatalogAreas(request.profile());
		if (!teacherProfileRepository.update(userId, request.expectedVersion(), request.profile())) {
			throw new StudentProfileConflictException(
					"Teacher profile changed during update; retrieve the latest version and retry.");
		}
		return getByUserId(userId);
	}

	public TeacherProfileResponse submit(String userId, StudentProfileSubmitRequest request) {
		TeacherProfileResponse current = getByUserId(userId);
		if (current.version() != request.expectedVersion()) {
			throw new StudentProfileConflictException(
					"Teacher profile changed since it was loaded; retrieve the latest version and retry.");
		}
		if (!"DRAFT".equals(current.profileStatus())) {
			throw new StudentProfileConflictException("Only a draft profile can be submitted.");
		}
		if (!teacherProfileRepository.submit(userId, request.expectedVersion())) {
			throw new StudentProfileConflictException(
					"Teacher profile changed during submission; retrieve the latest version and retry.");
		}
		return getByUserId(userId);
	}

	private void validateProfile(TeacherProfileRequest request) {
		if (request.educationDetails().graduationYear() > java.time.Year.now().getValue()) {
			throw new InvalidStudentProfileException("graduationYear cannot be in the future.");
		}
		requireOrderedTimes(request.availability().startTime(), request.availability().endTime(),
				"Availability startTime must be earlier than endTime.");
		for (TeacherProfileRequest.TimeSlot slot : request.availability().additionalTimeSlots()) {
			requireOrderedTimes(slot.startTime(), slot.endTime(),
					"Each additional time slot startTime must be earlier than endTime.");
		}
		Set<String> days = new HashSet<>();
		Set<String> allowedDays = Set.of(
				"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");
		for (String day : request.availability().availableDays()) {
			String normalizedDay = day.trim().toUpperCase(java.util.Locale.ROOT);
			if (!allowedDays.contains(normalizedDay)) {
				throw new InvalidStudentProfileException(
						"availableDays must contain valid weekday names.");
			}
			if (!days.add(normalizedDay)) {
				throw new InvalidStudentProfileException("availableDays must not contain duplicates.");
			}
		}
		Set<String> areaPairs = new HashSet<>();
		for (TeacherProfileRequest.TeachingArea area : request.teachingExpertise().areas()) {
			List<String> subcategoryIds = area.subcategoryIds();
			if (subcategoryIds == null || subcategoryIds.isEmpty()) {
				subcategoryIds = java.util.List.of(area.subcategoryId());
			}
			for (String subcategoryId : subcategoryIds) {
				String pair = area.categoryId().trim() + "\u0000" + subcategoryId.trim();
				if (!areaPairs.add(pair)) {
					throw new InvalidStudentProfileException(
							"Teaching expertise must not contain duplicate category and subcategory pairs.");
				}
			}
		}
	}

	private void validateCatalogAreas(TeacherProfileRequest request) {
		if (!teacherProfileRepository.areActiveCategorySubcategories(request.teachingExpertise().areas())) {
			throw new InvalidStudentProfileException(
					"Each teaching area must select an active subcategory belonging to its active category.");
		}
	}

	private void requireOrderedTimes(String start, String end, String message) {
		try {
			if (!LocalTime.parse(start).isBefore(LocalTime.parse(end))) {
				throw new InvalidStudentProfileException(message);
			}
		} catch (DateTimeParseException exception) {
			throw new InvalidStudentProfileException("Availability times must use 24-hour HH:mm format.");
		}
	}
}
