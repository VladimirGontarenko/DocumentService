-- liquibase formatted sql

-- changeset system:003-1
ALTER TABLE documents
    ADD CONSTRAINT chk_document_status
    CHECK (status IN ('DRAFT', 'SUBMITTED', 'APPROVED'));

-- changeset system:003-2
ALTER TABLE document_history
    ADD CONSTRAINT chk_history_action
    CHECK (action IN ('SUBMIT', 'APPROVE'));

-- changeset system:003-3
ALTER TABLE documents
    ADD CONSTRAINT chk_document_timestamps
    CHECK (created_at <= updated_at);

-- changeset system:003-4
ALTER TABLE approval_registry
    ADD CONSTRAINT chk_approval_timestamps
    CHECK (approved_at <= created_at);