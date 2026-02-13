-- Auth Service Database Schema
-- Migrated from OpenCms monolith CMS_USERS, CMS_GROUPS, CMS_GROUPUSERS, CMS_USERDATA tables
-- Source: OpenCmsCore.initConfiguration() lines 1723-1753

CREATE TABLE cms_users (
    user_id         VARCHAR(36) NOT NULL PRIMARY KEY,
    user_name       VARCHAR(128) NOT NULL UNIQUE,
    user_password   VARCHAR(255) NOT NULL,
    user_firstname  VARCHAR(128),
    user_lastname   VARCHAR(128),
    user_email      VARCHAR(128),
    user_lastlogin  BIGINT DEFAULT 0,
    user_flags      INTEGER DEFAULT 0,
    user_ou         VARCHAR(128) DEFAULT '/',
    user_datecreated BIGINT DEFAULT 0
);

CREATE TABLE cms_groups (
    group_id        VARCHAR(36) NOT NULL PRIMARY KEY,
    parent_group_id VARCHAR(36),
    group_name      VARCHAR(128) NOT NULL UNIQUE,
    group_description VARCHAR(255),
    group_flags     INTEGER DEFAULT 0,
    group_ou        VARCHAR(128) DEFAULT '/'
);

CREATE TABLE cms_groupusers (
    group_id        VARCHAR(36) NOT NULL,
    user_id         VARCHAR(36) NOT NULL,
    groupuser_flags INTEGER DEFAULT 0,
    PRIMARY KEY (group_id, user_id),
    CONSTRAINT fk_groupusers_group FOREIGN KEY (group_id) REFERENCES cms_groups(group_id),
    CONSTRAINT fk_groupusers_user FOREIGN KEY (user_id) REFERENCES cms_users(user_id)
);

CREATE TABLE cms_userdata (
    user_id         VARCHAR(36) NOT NULL,
    data_key        VARCHAR(255) NOT NULL,
    data_value      TEXT,
    data_type       INTEGER DEFAULT 0,
    PRIMARY KEY (user_id, data_key),
    CONSTRAINT fk_userdata_user FOREIGN KEY (user_id) REFERENCES cms_users(user_id)
);

-- Indexes for common query patterns from CmsSecurityManager
CREATE INDEX idx_users_ou ON cms_users(user_ou);
CREATE INDEX idx_users_email ON cms_users(user_email);
CREATE INDEX idx_groups_ou ON cms_groups(group_ou);
CREATE INDEX idx_groups_parent ON cms_groups(parent_group_id);
CREATE INDEX idx_groupusers_user ON cms_groupusers(user_id);
CREATE INDEX idx_userdata_user ON cms_userdata(user_id);

-- Organizational units table
CREATE TABLE cms_organizational_units (
    ou_id           VARCHAR(36) NOT NULL PRIMARY KEY,
    parent_ou_id    VARCHAR(36),
    ou_fqn          VARCHAR(255) NOT NULL UNIQUE,
    ou_description  VARCHAR(255),
    ou_flags        INTEGER DEFAULT 0
);

CREATE INDEX idx_ou_parent ON cms_organizational_units(parent_ou_id);

-- Token revocation tracking
CREATE TABLE cms_revoked_tokens (
    token_hash      VARCHAR(64) NOT NULL PRIMARY KEY,
    user_id         VARCHAR(36) NOT NULL,
    revoked_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at      TIMESTAMP NOT NULL
);

CREATE INDEX idx_revoked_tokens_expires ON cms_revoked_tokens(expires_at);
