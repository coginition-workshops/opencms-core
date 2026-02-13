-- Publishing Service Database Schema
-- Migrated from OpenCms CmsPublishEngine and CmsPublishManager
-- Source: OpenCmsCore lines 289-378, initialization lines 1723-1753

CREATE TABLE cms_publish_jobs (
    job_id          VARCHAR(36) NOT NULL PRIMARY KEY,
    project_id      VARCHAR(36),
    user_id         VARCHAR(36) NOT NULL,
    publish_tag     INTEGER,
    job_state       VARCHAR(20) NOT NULL DEFAULT 'QUEUED',
    date_created    BIGINT NOT NULL,
    date_started    BIGINT,
    date_finished   BIGINT,
    resource_count  INTEGER DEFAULT 0,
    error_message   VARCHAR(2048),
    publish_report  TEXT
);

CREATE TABLE cms_publish_resources (
    job_id          VARCHAR(36) NOT NULL,
    resource_id     VARCHAR(36) NOT NULL,
    resource_path   VARCHAR(1024),
    resource_state  INTEGER DEFAULT 0,
    publish_state   INTEGER DEFAULT 0,
    PRIMARY KEY (job_id, resource_id),
    CONSTRAINT fk_publish_resources_job FOREIGN KEY (job_id) REFERENCES cms_publish_jobs(job_id)
);

CREATE TABLE cms_publish_history (
    history_id      VARCHAR(36) NOT NULL PRIMARY KEY,
    publish_tag     INTEGER NOT NULL,
    structure_id    VARCHAR(36) NOT NULL,
    resource_id     VARCHAR(36) NOT NULL,
    resource_path   VARCHAR(1024),
    resource_state  INTEGER,
    resource_type   INTEGER,
    publish_date    BIGINT NOT NULL
);

CREATE INDEX idx_publish_jobs_state ON cms_publish_jobs(job_state);
CREATE INDEX idx_publish_jobs_user ON cms_publish_jobs(user_id);
CREATE INDEX idx_publish_jobs_created ON cms_publish_jobs(date_created);
CREATE INDEX idx_publish_resources_job ON cms_publish_resources(job_id);
CREATE INDEX idx_publish_history_tag ON cms_publish_history(publish_tag);
CREATE INDEX idx_publish_history_resource ON cms_publish_history(resource_id);
CREATE INDEX idx_publish_history_date ON cms_publish_history(publish_date);

CREATE SEQUENCE cms_publish_tag_seq START WITH 1 INCREMENT BY 1;
