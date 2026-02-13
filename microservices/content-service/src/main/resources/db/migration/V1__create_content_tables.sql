-- Content Service Database Schema
-- Migrated from OpenCms monolith VFS tables
-- Source: CmsResourceManager, CmsVfsDriver

CREATE TABLE cms_offline_resources (
    resource_id         VARCHAR(36) NOT NULL PRIMARY KEY,
    resource_type       INTEGER NOT NULL,
    resource_flags      INTEGER DEFAULT 0,
    date_created        BIGINT NOT NULL,
    date_lastmodified   BIGINT NOT NULL,
    resource_state      INTEGER DEFAULT 0,
    resource_size       INTEGER DEFAULT 0,
    user_created        VARCHAR(36) NOT NULL,
    user_lastmodified   VARCHAR(36) NOT NULL,
    sibling_count       INTEGER DEFAULT 1,
    date_content        BIGINT,
    resource_version    INTEGER DEFAULT 1
);

CREATE TABLE cms_offline_structure (
    structure_id        VARCHAR(36) NOT NULL PRIMARY KEY,
    resource_id         VARCHAR(36) NOT NULL,
    resource_path       VARCHAR(1024) NOT NULL,
    structure_state     INTEGER DEFAULT 0,
    date_released       BIGINT DEFAULT 0,
    date_expired        BIGINT DEFAULT 0,
    parent_id           VARCHAR(36),
    structure_version   INTEGER DEFAULT 1,
    CONSTRAINT fk_structure_resource FOREIGN KEY (resource_id) REFERENCES cms_offline_resources(resource_id)
);

CREATE TABLE cms_offline_contents (
    resource_id         VARCHAR(36) NOT NULL PRIMARY KEY,
    file_content        BYTEA,
    publish_tag_from    INTEGER DEFAULT 0,
    publish_tag_to      INTEGER DEFAULT 0,
    online_flag         INTEGER DEFAULT 0,
    CONSTRAINT fk_content_resource FOREIGN KEY (resource_id) REFERENCES cms_offline_resources(resource_id)
);

CREATE TABLE cms_offline_properties (
    property_id         VARCHAR(36) NOT NULL PRIMARY KEY,
    propertydef_id      VARCHAR(36) NOT NULL,
    property_mapping_id VARCHAR(36) NOT NULL,
    property_mapping_type INTEGER NOT NULL,
    property_value      VARCHAR(2048)
);

CREATE TABLE cms_online_resources (
    resource_id         VARCHAR(36) NOT NULL PRIMARY KEY,
    resource_type       INTEGER NOT NULL,
    resource_flags      INTEGER DEFAULT 0,
    date_created        BIGINT NOT NULL,
    date_lastmodified   BIGINT NOT NULL,
    resource_state      INTEGER DEFAULT 0,
    resource_size       INTEGER DEFAULT 0,
    user_created        VARCHAR(36) NOT NULL,
    user_lastmodified   VARCHAR(36) NOT NULL,
    sibling_count       INTEGER DEFAULT 1,
    date_content        BIGINT,
    resource_version    INTEGER DEFAULT 1
);

CREATE TABLE cms_online_structure (
    structure_id        VARCHAR(36) NOT NULL PRIMARY KEY,
    resource_id         VARCHAR(36) NOT NULL,
    resource_path       VARCHAR(1024) NOT NULL,
    structure_state     INTEGER DEFAULT 0,
    date_released       BIGINT DEFAULT 0,
    date_expired        BIGINT DEFAULT 0,
    parent_id           VARCHAR(36),
    structure_version   INTEGER DEFAULT 1,
    CONSTRAINT fk_online_structure_resource FOREIGN KEY (resource_id) REFERENCES cms_online_resources(resource_id)
);

CREATE TABLE cms_online_contents (
    resource_id         VARCHAR(36) NOT NULL PRIMARY KEY,
    file_content        BYTEA,
    publish_tag_from    INTEGER DEFAULT 0,
    publish_tag_to      INTEGER DEFAULT 0,
    online_flag         INTEGER DEFAULT 1,
    CONSTRAINT fk_online_content_resource FOREIGN KEY (resource_id) REFERENCES cms_online_resources(resource_id)
);

CREATE TABLE cms_online_properties (
    property_id         VARCHAR(36) NOT NULL PRIMARY KEY,
    propertydef_id      VARCHAR(36) NOT NULL,
    property_mapping_id VARCHAR(36) NOT NULL,
    property_mapping_type INTEGER NOT NULL,
    property_value      VARCHAR(2048)
);

CREATE TABLE cms_resource_locks (
    resource_path       VARCHAR(1024) NOT NULL PRIMARY KEY,
    user_id             VARCHAR(36) NOT NULL,
    project_id          VARCHAR(36),
    lock_type           INTEGER DEFAULT 1,
    lock_time           BIGINT
);

CREATE TABLE cms_propertydef (
    propertydef_id      VARCHAR(36) NOT NULL PRIMARY KEY,
    propertydef_name    VARCHAR(128) NOT NULL UNIQUE,
    propertydef_type    INTEGER DEFAULT 0
);

CREATE INDEX idx_offline_structure_path ON cms_offline_structure(resource_path);
CREATE INDEX idx_offline_structure_parent ON cms_offline_structure(parent_id);
CREATE INDEX idx_offline_structure_resource ON cms_offline_structure(resource_id);
CREATE INDEX idx_offline_resources_type ON cms_offline_resources(resource_type);
CREATE INDEX idx_offline_resources_state ON cms_offline_resources(resource_state);
CREATE INDEX idx_offline_properties_mapping ON cms_offline_properties(property_mapping_id, property_mapping_type);
CREATE INDEX idx_online_structure_path ON cms_online_structure(resource_path);
CREATE INDEX idx_online_structure_parent ON cms_online_structure(parent_id);
CREATE INDEX idx_locks_user ON cms_resource_locks(user_id);
