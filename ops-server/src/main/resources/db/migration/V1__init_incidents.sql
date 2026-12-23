CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE incidents (
    id UUID PRIMARY KEY,
    status VARCHAR(32) NOT NULL,
    reporter VARCHAR(255) NOT NULL,
    source VARCHAR(32) NOT NULL,
    raw_description TEXT NOT NULL,
    category VARCHAR(32),
    severity VARCHAR(32),
    affected_service VARCHAR(255),
    summary TEXT,
    suggested_tags JSONB,
    embedding vector(384),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_incidents_status ON incidents (status);
CREATE INDEX idx_incidents_severity ON incidents (severity);
CREATE INDEX idx_incidents_service ON incidents (affected_service);

CREATE TABLE incident_escalations (
    id UUID PRIMARY KEY,
    incident_id UUID NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    target_team VARCHAR(255) NOT NULL,
    reason TEXT NOT NULL,
    confirmed_by VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_incident_escalations_incident_id ON incident_escalations (incident_id);
