-- liquibase formatted sql

-- changeset system:001-1
CREATE TABLE documents
(
    id              BIGSERIAL PRIMARY KEY,
    document_number VARCHAR(50) UNIQUE  NOT NULL,
    author          VARCHAR(100)        NOT NULL,
    title           VARCHAR(255)        NOT NULL,
    status          VARCHAR(20)         NOT NULL,
    created_at      TIMESTAMP           NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP           NOT NULL DEFAULT NOW(),
    version         INTEGER             NOT NULL DEFAULT 0
);

COMMENT ON TABLE documents IS 'Documents table';
COMMENT ON COLUMN documents.document_number IS 'Unique document identifier';
COMMENT ON COLUMN documents.status IS 'Document status: DRAFT, SUBMITTED, APPROVED';
COMMENT ON COLUMN documents.version IS 'Optimistic lock version';

-- changeset system:001-2
CREATE TABLE document_history
(
    id          BIGSERIAL PRIMARY KEY,
    document_id BIGINT       NOT NULL,
    actor       VARCHAR(100) NOT NULL,
    action      VARCHAR(20)  NOT NULL,
    action_date TIMESTAMP    NOT NULL DEFAULT NOW(),
    comment     TEXT,

    CONSTRAINT fk_document_history_document
        FOREIGN KEY (document_id) REFERENCES documents(id) ON DELETE CASCADE
);

COMMENT ON TABLE document_history IS 'Document status change history';
COMMENT ON COLUMN document_history.action IS 'Action type: SUBMIT, APPROVE';

-- changeset system:001-3
CREATE TABLE approval_registry
(
    id               BIGSERIAL PRIMARY KEY,
    document_id      BIGINT       NOT NULL UNIQUE,
    approved_by      VARCHAR(100) NOT NULL,
    approved_at      TIMESTAMP    NOT NULL DEFAULT NOW(),
    registry_number  VARCHAR(50)  NOT NULL UNIQUE,
    created_at       TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_approval_registry_document
        FOREIGN KEY (document_id) REFERENCES documents(id) ON DELETE CASCADE
);

COMMENT ON TABLE approval_registry IS 'Registry of approved documents';
COMMENT ON COLUMN approval_registry.registry_number IS 'Unique registry number for approved document';