CREATE TABLE IF NOT EXISTS teacher_profiles (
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

CREATE TABLE IF NOT EXISTS teacher_profile_revisions (
    id TEXT PRIMARY KEY NOT NULL,
    profile_id TEXT NOT NULL,
    revision_number INTEGER NOT NULL CHECK (revision_number > 0),
    profile_status TEXT NOT NULL DEFAULT 'DRAFT'
        CHECK (profile_status IN ('DRAFT', 'PENDING', 'UNDER_REVIEW', 'APPROVED', 'REJECTED')),
    profile_json TEXT NOT NULL CHECK (json_valid(profile_json)),
    created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CONSTRAINT uq_teacher_profile_revision UNIQUE (profile_id, revision_number),
    FOREIGN KEY (profile_id) REFERENCES teacher_profiles(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_teacher_profiles_status_updated
    ON teacher_profiles(profile_status, updated_at);

CREATE INDEX IF NOT EXISTS idx_teacher_profile_revisions_profile
    ON teacher_profile_revisions(profile_id, revision_number DESC);

CREATE TRIGGER IF NOT EXISTS trg_teacher_profile_active_catalog_insert
BEFORE INSERT ON teacher_profile_revisions
WHEN EXISTS (
    SELECT 1
    FROM json_each(json_extract(NEW.profile_json, '$.teachingExpertise.areas')) area
    JOIN json_each(CASE
        WHEN json_type(area.value, '$.subcategoryIds') = 'array'
        THEN json_extract(area.value, '$.subcategoryIds')
        ELSE json_array(json_extract(area.value, '$.subcategoryId'))
    END) subject
    WHERE NOT EXISTS (
        SELECT 1 FROM categories c JOIN subcategories s ON s.category_id = c.id
        WHERE c.id = json_extract(area.value, '$.categoryId')
          AND s.id = subject.value
          AND c.is_active = 1 AND s.is_active = 1
    )
)
BEGIN
    SELECT RAISE(ABORT, 'Teacher profile areas must select active categories and matching subcategories.');
END;

CREATE TRIGGER IF NOT EXISTS trg_teacher_profile_active_catalog_update
BEFORE UPDATE OF profile_json ON teacher_profile_revisions
WHEN EXISTS (
    SELECT 1
    FROM json_each(json_extract(NEW.profile_json, '$.teachingExpertise.areas')) area
    JOIN json_each(CASE
        WHEN json_type(area.value, '$.subcategoryIds') = 'array'
        THEN json_extract(area.value, '$.subcategoryIds')
        ELSE json_array(json_extract(area.value, '$.subcategoryId'))
    END) subject
    WHERE NOT EXISTS (
        SELECT 1 FROM categories c JOIN subcategories s ON s.category_id = c.id
        WHERE c.id = json_extract(area.value, '$.categoryId')
          AND s.id = subject.value
          AND c.is_active = 1 AND s.is_active = 1
    )
)
BEGIN
    SELECT RAISE(ABORT, 'Teacher profile areas must select active categories and matching subcategories.');
END;
