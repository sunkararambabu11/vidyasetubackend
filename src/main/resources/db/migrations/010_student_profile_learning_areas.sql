ALTER TABLE student_profile_revisions
ADD COLUMN learning_areas_json TEXT NOT NULL DEFAULT '[]'
CHECK (json_valid(learning_areas_json));
