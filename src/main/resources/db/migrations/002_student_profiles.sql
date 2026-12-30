CREATE TABLE IF NOT EXISTS student_profiles (
    id TEXT PRIMARY KEY NOT NULL,
    user_id TEXT NOT NULL UNIQUE,
    current_revision_id TEXT NOT NULL,
    approved_revision_id TEXT,
    profile_status TEXT NOT NULL DEFAULT 'DRAFT'
        CHECK (profile_status IN ('DRAFT', 'PENDING', 'UNDER_REVIEW', 'APPROVED', 'REJECTED')),
    reviewed_by TEXT,
    reviewed_at TEXT,
    rejection_reason TEXT,
    version INTEGER NOT NULL DEFAULT 1 CHECK (version > 0),
    created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (reviewed_by) REFERENCES users(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS student_profile_revisions (
    id TEXT PRIMARY KEY NOT NULL,
    profile_id TEXT NOT NULL,
    revision_number INTEGER NOT NULL CHECK (revision_number > 0),
    profile_status TEXT NOT NULL DEFAULT 'DRAFT'
        CHECK (profile_status IN ('DRAFT', 'PENDING', 'UNDER_REVIEW', 'APPROVED', 'REJECTED')),
    full_name TEXT NOT NULL,
    email TEXT NOT NULL,
    phone_number TEXT NOT NULL,
    alternate_phone_number TEXT,
    address TEXT NOT NULL,
    profile_for TEXT NOT NULL CHECK (profile_for IN ('MYSELF', 'MY_CHILD')),
    guardian_name TEXT,
    guardian_phone_number TEXT,
    education_category TEXT NOT NULL,
    education_level TEXT NOT NULL,
    class_grade TEXT,
    degree TEXT,
    branch TEXT,
    current_year_semester TEXT,
    preferred_language TEXT NOT NULL,
    category_id TEXT NOT NULL,
    subcategory_id TEXT NOT NULL,
    learning_areas_json TEXT NOT NULL DEFAULT '[]'
        CHECK (json_valid(learning_areas_json)),
    learning_description TEXT NOT NULL,
    preferred_learning_mode TEXT NOT NULL,
    job_preparation_interests_json TEXT NOT NULL DEFAULT '[]'
        CHECK (json_valid(job_preparation_interests_json)),
    sports_activities_json TEXT NOT NULL DEFAULT '[]'
        CHECK (json_valid(sports_activities_json)),
    preferred_days_json TEXT NOT NULL CHECK (json_valid(preferred_days_json)),
    preferred_session TEXT NOT NULL,
    start_time TEXT NOT NULL,
    end_time TEXT NOT NULL,
    learning_mode TEXT NOT NULL,
    created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CONSTRAINT uq_student_profile_revision UNIQUE (profile_id, revision_number),
    FOREIGN KEY (profile_id) REFERENCES student_profiles(id) ON DELETE CASCADE,
    FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT,
    FOREIGN KEY (subcategory_id) REFERENCES subcategories(id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_student_profiles_status_updated
    ON student_profiles(profile_status, updated_at);

CREATE INDEX IF NOT EXISTS idx_student_profile_revisions_profile
    ON student_profile_revisions(profile_id, revision_number DESC);

CREATE TRIGGER IF NOT EXISTS trg_student_profile_revision_active_catalog_insert
BEFORE INSERT ON student_profile_revisions
WHEN NOT EXISTS (
    SELECT 1
    FROM categories c
    JOIN subcategories s ON s.category_id = c.id
    WHERE c.id = NEW.category_id
      AND s.id = NEW.subcategory_id
      AND c.is_active = 1
      AND s.is_active = 1
)
BEGIN
    SELECT RAISE(ABORT, 'Student profile must select an active category and matching subcategory.');
END;

CREATE TRIGGER IF NOT EXISTS trg_student_profile_revision_active_catalog_update
BEFORE UPDATE OF category_id, subcategory_id ON student_profile_revisions
WHEN NOT EXISTS (
    SELECT 1
    FROM categories c
    JOIN subcategories s ON s.category_id = c.id
    WHERE c.id = NEW.category_id
      AND s.id = NEW.subcategory_id
      AND c.is_active = 1
      AND s.is_active = 1
)
BEGIN
    SELECT RAISE(ABORT, 'Student profile must select an active category and matching subcategory.');
END;
