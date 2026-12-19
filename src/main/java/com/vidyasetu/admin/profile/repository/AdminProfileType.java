package com.vidyasetu.admin.profile.repository;

public enum AdminProfileType {
	STUDENT("student_profiles", "student_profile_revisions"),
	TEACHER("teacher_profiles", "teacher_profile_revisions");

	private final String profileTable;
	private final String revisionTable;

	AdminProfileType(String profileTable, String revisionTable) {
		this.profileTable = profileTable;
		this.revisionTable = revisionTable;
	}

	public String profileTable() {
		return profileTable;
	}

	public String revisionTable() {
		return revisionTable;
	}
}
