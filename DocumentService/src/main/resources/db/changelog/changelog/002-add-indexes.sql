-- liquibase formatted sql

-- changeset system:002-1
CREATE INDEX idx_documents_status ON documents(status);
CREATE INDEX idx_documents_author ON documents(author);
CREATE INDEX idx_documents_created_at ON documents(created_at);
CREATE INDEX idx_documents_updated_at ON documents(updated_at);

-- changeset system:002-2
CREATE INDEX idx_document_history_document_id ON document_history(document_id);
CREATE INDEX idx_document_history_action_date ON document_history(action_date);

-- changeset system:002-3
CREATE INDEX idx_approval_registry_document_id ON approval_registry(document_id);
CREATE INDEX idx_approval_registry_approved_at ON approval_registry(approved_at);

-- changeset system:002-4
CREATE INDEX idx_documents_number ON documents(document_number);
CREATE INDEX idx_approval_registry_number ON approval_registry(registry_number);