package com.vidyasetu.teacher.directory.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.vidyasetu.teacher.directory.dto.TeacherDirectoryDetails;
import com.vidyasetu.teacher.directory.dto.TeacherDirectorySummary;
import com.vidyasetu.teacher.directory.repository.TeacherDirectoryRepository;
import com.vidyasetu.teacher.directory.service.TeacherDirectoryExceptions.TeacherDirectoryProfileNotFoundException;

@Service
public class TeacherDirectoryService {
	private final TeacherDirectoryRepository teacherDirectoryRepository;

	public TeacherDirectoryService(TeacherDirectoryRepository teacherDirectoryRepository) {
		this.teacherDirectoryRepository = teacherDirectoryRepository;
	}

	public List<TeacherDirectorySummary> listApprovedTeachers(int limit, int offset) {
		return teacherDirectoryRepository.findApprovedTeachers(limit, offset);
	}

	public TeacherDirectoryDetails getApprovedTeacher(String profileId) {
		return teacherDirectoryRepository.findApprovedTeacher(profileId)
				.orElseThrow(TeacherDirectoryProfileNotFoundException::new);
	}
}
