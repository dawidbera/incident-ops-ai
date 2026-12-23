CREATE TABLE runbook_documents (
    id UUID PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    source_path VARCHAR(512) NOT NULL UNIQUE,
    service_name VARCHAR(255) NOT NULL,
    access_level VARCHAR(32) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    indexed_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_runbook_documents_service_access
    ON runbook_documents (service_name, access_level);

CREATE TABLE runbook_chunks (
    id UUID PRIMARY KEY,
    document_id UUID NOT NULL REFERENCES runbook_documents(id) ON DELETE CASCADE,
    chunk_index INT NOT NULL,
    content TEXT NOT NULL,
    metadata JSONB NOT NULL,
    embedding vector(384) NOT NULL
);

CREATE INDEX idx_runbook_chunks_document_id ON runbook_chunks (document_id);
CREATE INDEX idx_runbook_chunks_embedding
    ON runbook_chunks USING hnsw (embedding vector_cosine_ops);
