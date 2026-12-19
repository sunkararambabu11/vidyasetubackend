CREATE TABLE IF NOT EXISTS categories (
    id TEXT PRIMARY KEY NOT NULL,
    code TEXT NOT NULL COLLATE NOCASE UNIQUE,
    name TEXT NOT NULL,
    description TEXT,
    is_active INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1)),
    created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
);

CREATE TABLE IF NOT EXISTS subcategories (
    id TEXT PRIMARY KEY NOT NULL,
    category_id TEXT NOT NULL,
    code TEXT NOT NULL COLLATE NOCASE,
    name TEXT NOT NULL,
    description TEXT,
    is_active INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1)),
    created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CONSTRAINT fk_subcategories_category
        FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT,
    CONSTRAINT uq_subcategories_category_code UNIQUE (category_id, code)
);

CREATE INDEX IF NOT EXISTS idx_subcategories_category_active
    ON subcategories(category_id, is_active, name COLLATE NOCASE);

INSERT INTO categories (id, code, name, description)
VALUES
    ('category-school', 'SCHOOL', 'School', 'School classes and learning.'),
    ('category-degree', 'DEGREE', 'Degree', 'Degree courses and subjects.'),
    ('category-job-preparation', 'JOB_PREPARATION', 'Job Preparation', 'Competitive and professional exam preparation.'),
    ('category-sports', 'SPORTS', 'Sports', 'Sports, wellness, and activities.')
ON CONFLICT(code) DO NOTHING;

WITH seed(category_code, id, code, name) AS (
    VALUES
        ('SCHOOL', 'subcategory-school-class-4', 'CLASS_4', 'Class 4'),
        ('SCHOOL', 'subcategory-school-class-5', 'CLASS_5', 'Class 5'),
        ('SCHOOL', 'subcategory-school-class-6', 'CLASS_6', 'Class 6'),
        ('SCHOOL', 'subcategory-school-class-7', 'CLASS_7', 'Class 7'),
        ('SCHOOL', 'subcategory-school-class-8', 'CLASS_8', 'Class 8'),
        ('SCHOOL', 'subcategory-school-class-9', 'CLASS_9', 'Class 9'),
        ('SCHOOL', 'subcategory-school-class-10', 'CLASS_10', 'Class 10'),
        ('SCHOOL', 'subcategory-school-class-11', 'CLASS_11', 'Class 11'),
        ('SCHOOL', 'subcategory-school-class-12', 'CLASS_12', 'Class 12'),
        ('DEGREE', 'subcategory-degree-btech', 'BTECH', 'B.Tech'),
        ('DEGREE', 'subcategory-degree-bsc', 'BSC', 'B.Sc'),
        ('DEGREE', 'subcategory-degree-bcom', 'BCOM', 'B.Com'),
        ('DEGREE', 'subcategory-degree-bba', 'BBA', 'BBA'),
        ('DEGREE', 'subcategory-degree-bca', 'BCA', 'BCA'),
        ('DEGREE', 'subcategory-degree-mba', 'MBA', 'MBA'),
        ('DEGREE', 'subcategory-degree-mca', 'MCA', 'MCA'),
        ('JOB_PREPARATION', 'subcategory-job-upsc', 'UPSC', 'UPSC'),
        ('JOB_PREPARATION', 'subcategory-job-ssc', 'SSC', 'SSC'),
        ('JOB_PREPARATION', 'subcategory-job-banking', 'BANKING', 'Banking'),
        ('JOB_PREPARATION', 'subcategory-job-gate', 'GATE', 'GATE'),
        ('JOB_PREPARATION', 'subcategory-job-it-placements', 'IT_PLACEMENTS', 'IT Placements'),
        ('SPORTS', 'subcategory-sports-yoga', 'YOGA', 'Yoga'),
        ('SPORTS', 'subcategory-sports-meditation', 'MEDITATION', 'Meditation'),
        ('SPORTS', 'subcategory-sports-indoor-games', 'INDOOR_GAMES', 'Indoor Games'),
        ('SPORTS', 'subcategory-sports-outdoor-games', 'OUTDOOR_GAMES', 'Outdoor Games')
)
INSERT INTO subcategories (id, category_id, code, name)
SELECT seed.id, categories.id, seed.code, seed.name
FROM seed
JOIN categories ON categories.code = seed.category_code
WHERE 1
ON CONFLICT DO NOTHING;
