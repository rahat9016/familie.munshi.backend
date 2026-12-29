-- Job openings (admin Career pages, public careers page) and applications.
CREATE TABLE careers (
    id           uuid         PRIMARY KEY,
    title        varchar(200) NOT NULL,
    image_key    varchar(500),
    salary_range varchar(100) NOT NULL DEFAULT '',
    description  text         NOT NULL DEFAULT '',
    vacancy      integer      NOT NULL DEFAULT 1 CHECK (vacancy >= 1),
    location     varchar(200) NOT NULL DEFAULT '',
    experience   varchar(200) NOT NULL DEFAULT '',
    deadline     date         NOT NULL,
    is_active    boolean      NOT NULL DEFAULT false,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_careers_created ON careers (created_at DESC);
CREATE INDEX idx_careers_open ON careers (deadline) WHERE is_active;

CREATE TABLE career_applicants (
    id           uuid         PRIMARY KEY,
    career_id    uuid         NOT NULL REFERENCES careers (id) ON DELETE CASCADE,
    name         varchar(200) NOT NULL,
    email        varchar(320) NOT NULL,
    phone        varchar(30)  NOT NULL,
    cover_letter text,
    resume_key   varchar(500) NOT NULL,
    resume_name  varchar(255) NOT NULL,
    created_at   timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_career_applicants_career ON career_applicants (career_id, created_at DESC);
CREATE INDEX idx_career_applicants_created ON career_applicants (created_at DESC);
