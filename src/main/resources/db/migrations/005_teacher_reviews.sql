CREATE TABLE IF NOT EXISTS teacher_reviews (
    id TEXT PRIMARY KEY NOT NULL,
    teacher_profile_id TEXT NOT NULL,
    student_user_id TEXT NOT NULL,
    rating INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5),
    review_text TEXT NOT NULL
        CHECK (length(trim(review_text)) BETWEEN 1 AND 2000),
    created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CONSTRAINT uq_teacher_review_per_student
        UNIQUE (teacher_profile_id, student_user_id),
    FOREIGN KEY (teacher_profile_id) REFERENCES teacher_profiles(id) ON DELETE CASCADE,
    FOREIGN KEY (student_user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_teacher_reviews_teacher_created
    ON teacher_reviews(teacher_profile_id, created_at DESC, id DESC);
