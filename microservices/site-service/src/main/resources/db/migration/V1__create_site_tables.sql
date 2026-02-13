-- Site Service Database Schema
-- Migrated from CmsSiteManagerImpl
-- Source: src/org/opencms/site/CmsSiteManagerImpl.java

CREATE TABLE cms_sites (
    site_id         VARCHAR(36) NOT NULL PRIMARY KEY,
    site_root       VARCHAR(255) NOT NULL UNIQUE,
    title           VARCHAR(255),
    server_url      VARCHAR(255),
    secure_url      VARCHAR(255),
    ssl_mode        VARCHAR(20) DEFAULT 'no',
    position        INTEGER DEFAULT 0,
    error_page      VARCHAR(512),
    is_webserver    BOOLEAN DEFAULT FALSE,
    date_created    BIGINT,
    parameters      TEXT
);

CREATE TABLE cms_site_aliases (
    alias_id        VARCHAR(36) NOT NULL PRIMARY KEY,
    site_id         VARCHAR(36) NOT NULL,
    alias_url       VARCHAR(255) NOT NULL,
    redirect_mode   VARCHAR(20) DEFAULT 'none',
    CONSTRAINT fk_alias_site FOREIGN KEY (site_id) REFERENCES cms_sites(site_id)
);

CREATE TABLE cms_site_alternative_roots (
    alt_root_id     VARCHAR(36) NOT NULL PRIMARY KEY,
    site_id         VARCHAR(36) NOT NULL,
    title_suffix    VARCHAR(128),
    path_prefix     VARCHAR(255),
    CONSTRAINT fk_alt_root_site FOREIGN KEY (site_id) REFERENCES cms_sites(site_id)
);

CREATE INDEX idx_sites_server_url ON cms_sites(server_url);
CREATE INDEX idx_aliases_site ON cms_site_aliases(site_id);
CREATE INDEX idx_aliases_url ON cms_site_aliases(alias_url);
CREATE INDEX idx_alt_roots_site ON cms_site_alternative_roots(site_id);
