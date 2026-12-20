CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(320) NOT NULL,
    password_hash TEXT,
    full_name VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_users_email_lower ON users (lower(email));

CREATE TABLE user_auth_identities (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider VARCHAR(40) NOT NULL,
    provider_subject VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_user_auth_identities_provider
        CHECK (provider IN ('GOOGLE', 'GITHUB', 'MICROSOFT'))
);

CREATE UNIQUE INDEX ux_user_auth_provider_subject
    ON user_auth_identities (provider, provider_subject);
CREATE INDEX ix_user_auth_identities_user_id
    ON user_auth_identities (user_id);

CREATE TABLE interview_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    status VARCHAR(24) NOT NULL,
    type VARCHAR(24) NOT NULL,
    difficulty VARCHAR(16) NOT NULL,
    persona VARCHAR(32) NOT NULL,
    target_duration_min INTEGER NOT NULL,
    resume_text TEXT NOT NULL,
    jd_text TEXT NOT NULL,
    candidate_context JSONB,
    blueprint JSONB,
    state_tracker JSONB NOT NULL DEFAULT '{}'::jsonb,
    started_at TIMESTAMPTZ,
    ended_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_interview_sessions_status
        CHECK (status IN (
            'DRAFT', 'INTAKE_PARSED', 'BLUEPRINT_READY', 'IN_PROGRESS',
            'EVALUATING', 'COMPLETED', 'FAILED', 'ABANDONED'
        )),
    CONSTRAINT ck_interview_sessions_type
        CHECK (type IN (
            'TECHNICAL', 'SYSTEM_DESIGN', 'BEHAVIORAL',
            'PROJECT_DEEP_DIVE', 'MIXED'
        )),
    CONSTRAINT ck_interview_sessions_difficulty
        CHECK (difficulty IN ('JUNIOR', 'MID', 'SENIOR', 'STAFF')),
    CONSTRAINT ck_interview_sessions_persona
        CHECK (persona IN (
            'SUPPORTIVE_MENTOR', 'STRICT_BAR_RAISER', 'HIRING_MANAGER'
        )),
    CONSTRAINT ck_interview_sessions_duration
        CHECK (target_duration_min BETWEEN 5 AND 180),
    CONSTRAINT ck_interview_sessions_context_object
        CHECK (candidate_context IS NULL OR jsonb_typeof(candidate_context) = 'object'),
    CONSTRAINT ck_interview_sessions_blueprint_object
        CHECK (blueprint IS NULL OR jsonb_typeof(blueprint) = 'object'),
    CONSTRAINT ck_interview_sessions_state_object
        CHECK (jsonb_typeof(state_tracker) = 'object'),
    CONSTRAINT ck_interview_sessions_timestamps
        CHECK (ended_at IS NULL OR started_at IS NULL OR ended_at >= started_at)
);

CREATE INDEX ix_interview_sessions_user_created
    ON interview_sessions (user_id, created_at DESC);
CREATE INDEX ix_interview_sessions_user_status
    ON interview_sessions (user_id, status);

CREATE TABLE interview_turns (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES interview_sessions(id) ON DELETE CASCADE,
    turn_index INTEGER NOT NULL,
    role VARCHAR(16) NOT NULL,
    topic VARCHAR(200),
    content TEXT NOT NULL,
    code_snippet TEXT,
    is_follow_up BOOLEAN NOT NULL DEFAULT FALSE,
    is_hint BOOLEAN NOT NULL DEFAULT FALSE,
    is_skipped BOOLEAN NOT NULL DEFAULT FALSE,
    latency_ms BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_interview_turns_session_index UNIQUE (session_id, turn_index),
    CONSTRAINT ck_interview_turns_role CHECK (role IN ('CANDIDATE', 'INTERVIEWER')),
    CONSTRAINT ck_interview_turns_index CHECK (turn_index >= 0),
    CONSTRAINT ck_interview_turns_latency CHECK (latency_ms IS NULL OR latency_ms >= 0),
    CONSTRAINT ck_interview_turns_skipped
        CHECK (NOT is_skipped OR role = 'CANDIDATE')
);

CREATE INDEX ix_interview_turns_session_created
    ON interview_turns (session_id, created_at);

CREATE TABLE evaluation_reports (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL UNIQUE
        REFERENCES interview_sessions(id) ON DELETE CASCADE,
    overall_score INTEGER NOT NULL,
    hire_signal VARCHAR(16) NOT NULL,
    dimension_scores JSONB NOT NULL,
    question_feedback JSONB NOT NULL,
    study_checklist JSONB NOT NULL,
    recurring_gaps JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_evaluation_reports_score CHECK (overall_score BETWEEN 0 AND 100),
    CONSTRAINT ck_evaluation_reports_hire_signal
        CHECK (hire_signal IN ('STRONG_HIRE', 'HIRE', 'LEAN_HIRE', 'NO_HIRE')),
    CONSTRAINT ck_evaluation_reports_dimensions_object
        CHECK (jsonb_typeof(dimension_scores) = 'object'),
    CONSTRAINT ck_evaluation_reports_feedback_array
        CHECK (jsonb_typeof(question_feedback) = 'array'),
    CONSTRAINT ck_evaluation_reports_checklist_array
        CHECK (jsonb_typeof(study_checklist) = 'array'),
    CONSTRAINT ck_evaluation_reports_gaps_array
        CHECK (jsonb_typeof(recurring_gaps) = 'array')
);

CREATE TABLE llm_audit_logs (
    id UUID PRIMARY KEY,
    session_id UUID REFERENCES interview_sessions(id) ON DELETE SET NULL,
    agent_phase VARCHAR(32) NOT NULL,
    model_name VARCHAR(120) NOT NULL,
    prompt_tokens INTEGER,
    completion_tokens INTEGER,
    latency_ms BIGINT,
    status VARCHAR(16) NOT NULL,
    error_message TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_llm_audit_logs_phase
        CHECK (agent_phase IN ('INTAKE', 'BLUEPRINT', 'INTERVIEW', 'EVALUATION')),
    CONSTRAINT ck_llm_audit_logs_status
        CHECK (status IN ('SUCCESS', 'FAILED', 'TIMEOUT')),
    CONSTRAINT ck_llm_audit_logs_prompt_tokens
        CHECK (prompt_tokens IS NULL OR prompt_tokens >= 0),
    CONSTRAINT ck_llm_audit_logs_completion_tokens
        CHECK (completion_tokens IS NULL OR completion_tokens >= 0),
    CONSTRAINT ck_llm_audit_logs_latency
        CHECK (latency_ms IS NULL OR latency_ms >= 0)
);

CREATE INDEX ix_llm_audit_logs_session_created
    ON llm_audit_logs (session_id, created_at);
