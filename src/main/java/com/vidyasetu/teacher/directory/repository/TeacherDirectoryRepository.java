package com.vidyasetu.teacher.directory.repository;

import java.util.List;
import java.util.Optional;

import com.vidyasetu.teacher.directory.dto.TeacherDirectoryDetails;
import com.vidyasetu.teacher.directory.dto.TeacherDirectorySummary;

public interface TeacherDirectoryRepository {
	List<TeacherDirectorySummary> findApprovedTeachers(int limit, int offset);

	Optional<TeacherDirectoryDetails> findApprovedTeacher(String profileId);
}
