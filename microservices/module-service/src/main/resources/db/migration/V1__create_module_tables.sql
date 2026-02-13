-- Module Service Database Schema
-- Migrated from CmsModuleManager
-- Source: OpenCmsCore, opencms-modules.xml configuration

CREATE TABLE cms_modules (
    module_id       VARCHAR(36) NOT NULL PRIMARY KEY,
    module_name     VARCHAR(255) NOT NULL UNIQUE,
    nice_name       VARCHAR(255),
    version         VARCHAR(20),
    description     VARCHAR(1024),
    group_name      VARCHAR(255),
    action_class    VARCHAR(255),
    author_name     VARCHAR(128),
    author_email    VARCHAR(128),
    date_installed  BIGINT,
    date_created    BIGINT,
    is_active       BOOLEAN DEFAULT TRUE,
    parameters      TEXT,
    dependencies    TEXT,
    export_points   TEXT,
    resources       TEXT
);

CREATE TABLE cms_module_resources (
    resource_id     VARCHAR(36) NOT NULL PRIMARY KEY,
    module_id       VARCHAR(36) NOT NULL,
    resource_path   VARCHAR(1024) NOT NULL,
    resource_type   VARCHAR(64),
    CONSTRAINT fk_module_resource FOREIGN KEY (module_id) REFERENCES cms_modules(module_id)
);

CREATE TABLE cms_module_export_points (
    export_point_id VARCHAR(36) NOT NULL PRIMARY KEY,
    module_id       VARCHAR(36) NOT NULL,
    source_path     VARCHAR(512) NOT NULL,
    destination_path VARCHAR(512) NOT NULL,
    CONSTRAINT fk_module_export FOREIGN KEY (module_id) REFERENCES cms_modules(module_id)
);

CREATE INDEX idx_modules_name ON cms_modules(module_name);
CREATE INDEX idx_modules_group ON cms_modules(group_name);
CREATE INDEX idx_modules_active ON cms_modules(is_active);
CREATE INDEX idx_module_resources_module ON cms_module_resources(module_id);
CREATE INDEX idx_module_exports_module ON cms_module_export_points(module_id);
