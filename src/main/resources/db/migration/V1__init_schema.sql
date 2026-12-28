-- TalentVault Candidate Management System - Initial Schema
-- Portable across H2 (PostgreSQL compatibility mode) and PostgreSQL 16+.

CREATE TABLE candidates (
    id                  UUID            NOT NULL,
    first_name          VARCHAR(100)    NOT NULL,
    last_name           VARCHAR(100)    NOT NULL,
    email               VARCHAR(255)    NOT NULL,
    phone               VARCHAR(32),
    current_title       VARCHAR(150),
    current_company     VARCHAR(150),
    location            VARCHAR(150),
    years_of_experience NUMERIC(4, 1)   NOT NULL DEFAULT 0.0,
    expected_salary     NUMERIC(12, 2),
    currency            VARCHAR(3)      NOT NULL DEFAULT 'USD',
    status              VARCHAR(32)     NOT NULL DEFAULT 'NEW',
    source              VARCHAR(32)     NOT NULL DEFAULT 'OTHER',
    linkedin_url        VARCHAR(500),
    resume_url          VARCHAR(500),
    summary             TEXT,
    version             BIGINT          NOT NULL DEFAULT 0,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    deleted_at          TIMESTAMP WITH TIME ZONE,
    deleted_epoch       BIGINT          NOT NULL DEFAULT 0,

    CONSTRAINT pk_candidates PRIMARY KEY (id),
    CONSTRAINT uq_candidates_email_active UNIQUE (email, deleted_epoch),
    CONSTRAINT ck_candidates_experience CHECK (years_of_experience >= 0 AND years_of_experience <= 60),
    CONSTRAINT ck_candidates_salary CHECK (expected_salary IS NULL OR expected_salary >= 0)
);

CREATE TABLE skills (
    id      UUID         NOT NULL,
    name    VARCHAR(80)  NOT NULL,

    CONSTRAINT pk_skills PRIMARY KEY (id),
    CONSTRAINT uq_skills_name UNIQUE (name)
);

CREATE TABLE candidate_skills (
    candidate_id UUID NOT NULL,
    skill_id     UUID NOT NULL,

    CONSTRAINT pk_candidate_skills PRIMARY KEY (candidate_id, skill_id),
    CONSTRAINT fk_cs_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id) ON DELETE CASCADE,
    CONSTRAINT fk_cs_skill FOREIGN KEY (skill_id) REFERENCES skills (id) ON DELETE RESTRICT
);

CREATE TABLE candidate_notes (
    id           UUID         NOT NULL,
    candidate_id UUID         NOT NULL,
    author       VARCHAR(120) NOT NULL,
    content      TEXT         NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT pk_candidate_notes PRIMARY KEY (id),
    CONSTRAINT fk_notes_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id) ON DELETE CASCADE
);

-- Indexes tuned for common filtering, sorting, and join workloads
CREATE INDEX idx_candidates_status_deleted ON candidates (status, deleted_at);
CREATE INDEX idx_candidates_location_deleted ON candidates (location, deleted_at);
CREATE INDEX idx_candidates_experience ON candidates (years_of_experience);
CREATE INDEX idx_candidates_expected_salary ON candidates (expected_salary);
CREATE INDEX idx_candidates_source ON candidates (source);
CREATE INDEX idx_candidates_created_at ON candidates (created_at);
CREATE INDEX idx_candidate_skills_skill ON candidate_skills (skill_id, candidate_id);
CREATE INDEX idx_candidate_notes_candidate_created ON candidate_notes (candidate_id, created_at);
