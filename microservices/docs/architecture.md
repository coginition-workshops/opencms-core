# OpenCms Microservices Architecture

## Overview

This document describes the microservices architecture migrated from the OpenCms servlet monolith using the Strangler Fig pattern. The migration decomposes `OpenCmsCore` and its managers into 8 independently deployable services.

## Service Map

| Service | Port | Database | Source Component |
|---------|------|----------|-----------------|
| Auth Service | 8081 | opencms_auth | CmsSecurityManager, CmsLoginManager, CmsRoleManager, CmsOrgUnitManager |
| Content Service | 8082 | opencms_content | CmsResourceManager, CmsLockManager, CmsAliasManager |
| Publish Service | 8083 | opencms_publish | CmsPublishEngine, CmsPublishManager |
| Search Service | 8084 | Solr | CmsSearchManager |
| Workplace Service | 8085 | - | CmsUIServlet, CmsWorkplaceAppManager |
| Site Service | 8086 | opencms_site | CmsSiteManagerImpl |
| ADE Service | 8087 | - | CmsADEManager, GWT RPC services |
| Module Service | 8088 | opencms_module | CmsModuleManager |

## Infrastructure Components

| Component | Port | Purpose |
|-----------|------|---------|
| PostgreSQL | 5432 | Primary database |
| Redis | 6379 | Distributed cache (replaces RequestCache, CmsVfsMemoryObjectCache) |
| Kafka | 9092 | Event bus for inter-service communication |
| Zookeeper | 2181 | Kafka coordination |
| Kong | 8000/8001 | API Gateway (request routing, rate limiting, JWT validation) |
| Consul | 8500 | Service discovery and health checking |
| Debezium | 8083 | Change Data Capture for data synchronization |
| Jaeger | 16686 | Distributed tracing UI |
| Solr | 8983 | Full-text search engine |

## Request Flow

```
Client Request
     │
     ▼
  Kong API Gateway (port 8000)
     │ ─── JWT validation, rate limiting, correlation ID
     │
     ├── /auth/*     → Auth Service (8081)
     ├── /content/*  → Content Service (8082)
     ├── /publish/*  → Publish Service (8083)
     ├── /search/*   → Search Service (8084)
     ├── /solr/*     → Search Service (8084)
     ├── /workplace/*→ Workplace BFF Service (8085)
     ├── /sites/*    → Site Service (8086)
     ├── /ade/*      → ADE Service (8087)
     ├── /modules/*  → Module Service (8088)
     └── /*          → Monolith Fallback
```

## Event-Driven Architecture

### Kafka Topics

| Topic | Producers | Consumers | Events |
|-------|-----------|-----------|--------|
| opencms.content.changes | Content Service | Search Service | RESOURCE_CREATED, RESOURCE_MODIFIED, RESOURCE_DELETED, RESOURCE_MOVED, RESOURCE_COPIED |
| opencms.content.locks | Content Service | - | RESOURCE_LOCKED, RESOURCE_UNLOCKED |
| opencms.publish.events | Publish Service | Search Service, Content Service | PUBLISH_STARTED, PUBLISH_COMPLETED, PUBLISH_FAILED |
| opencms.auth.events | Auth Service | - | USER_LOGGED_IN, USER_LOGGED_OUT, USER_CREATED, USER_MODIFIED, USER_DELETED |
| opencms.auth.permissions | Auth Service | Content Service | PERMISSION_CHANGED |
| opencms.cache.invalidation | Any Service | Content Service | Cache invalidation requests |
| opencms.site.events | Site Service | - | SITE_CREATED, SITE_MODIFIED, SITE_DELETED |
| opencms.module.events | Module Service | - | MODULE_INSTALLED, MODULE_UPDATED, MODULE_DELETED |
| opencms.search.commands | Any Service | Search Service | INDEX_REBUILD_REQUESTED |

## Distributed Caching Strategy

The monolith's in-memory caches are replaced with Redis:

| Monolith Cache | Redis Key Pattern | TTL |
|---------------|-------------------|-----|
| RequestCache | content:resource:{path} | 300s |
| CmsVfsMemoryObjectCache | content:vfs:{key} | 600s |
| Permission cache | auth:permissions:{userId}:{path} | 300s |
| ADE configuration | ade:config:{sitemapPath} | 600s |

## Request Context Propagation

The monolith's thread-local `CmsObject` is replaced with:

1. **JWT Token**: Contains userId, userName, siteRoot, projectName, locale, roles
2. **W3C Trace Context**: Propagated via OpenTelemetry for distributed tracing
3. **Correlation ID**: X-Correlation-Id header for request tracking across services

## Circuit Breaker Pattern

Each service uses Resilience4j circuit breakers for fallback to the monolith:

- **Failure threshold**: 50% of requests in sliding window
- **Wait duration in open state**: 30 seconds
- **Permitted calls in half-open state**: 5
- **Named breakers**: auth-service, content-service, search-service, publish-service

## Database Schema Ownership

Each service owns its database tables:

- **Auth Service**: cms_users, cms_groups, cms_groupusers, cms_userdata, cms_organizational_units
- **Content Service**: cms_offline_structure, cms_offline_resources, cms_offline_contents, cms_offline_properties, cms_online_*, cms_resource_locks
- **Publish Service**: cms_publish_jobs, cms_publish_resources, cms_publish_history
- **Site Service**: cms_sites, cms_site_aliases, cms_site_alternative_roots
- **Module Service**: cms_modules, cms_module_resources, cms_module_export_points

## API Documentation

### Auth Service Endpoints

| Method | Path | Description |
|--------|------|-------------|
| POST | /auth/login | Authenticate user, returns JWT tokens |
| POST | /auth/logout | Revoke access token |
| POST | /auth/validate-token | Validate JWT token |
| GET | /auth/user/{userId} | Get user by ID |
| POST | /auth/user | Create user |
| PUT | /auth/user/{userId} | Update user |
| DELETE | /auth/user/{userId} | Delete user |
| GET | /auth/permissions/{userId}/{resourcePath} | Check permissions |
| POST | /auth/roles/{userId} | Assign roles |

### Content Service Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | /content/resource/{path} | Read resource by VFS path |
| POST | /content/resource | Create resource |
| PUT | /content/resource/{path} | Update resource |
| DELETE | /content/resource/{path} | Delete resource |
| POST | /content/resource/{path}/lock | Lock resource |
| DELETE | /content/resource/{path}/lock | Unlock resource |
| GET | /content/resource/{path}/properties | Get properties |
| PUT | /content/resource/{path}/properties | Update properties |
| GET | /content/resource/{path}/history | Get version history |
| POST | /content/resource/{path}/copy | Copy resource |
| POST | /content/resource/{path}/move | Move resource |

### Publish Service Endpoints

| Method | Path | Description |
|--------|------|-------------|
| POST | /publish/job | Create publish job |
| GET | /publish/job/{jobId} | Get publish job status |
| GET | /publish/queue | Get active publish queue |
| DELETE | /publish/job/{jobId} | Cancel publish job |
| GET | /publish/history | Get publish history |

### Search Service Endpoints

| Method | Path | Description |
|--------|------|-------------|
| POST | /search/query | Execute search query |
| POST | /search/index/{indexName}/rebuild | Rebuild search index |
| POST | /search/index/{indexName}/update | Update index document |
| GET | /search/index/{indexName}/status | Get index status |
| DELETE | /search/index/{indexName} | Delete index contents |

### Site Service Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | /sites | List all sites |
| GET | /sites/{siteId} | Get site by ID |
| GET | /sites/by-root | Get site by site root |
| GET | /sites/match | Match site by server URL |
| POST | /sites | Create site |
| PUT | /sites/{siteId} | Update site |
| DELETE | /sites/{siteId} | Delete site |

### Module Service Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | /modules | List all modules |
| GET | /modules/{moduleId} | Get module by ID |
| GET | /modules/by-name | Get module by name |
| POST | /modules | Install module |
| PUT | /modules/{moduleId} | Update module |
| DELETE | /modules/{moduleId} | Delete module |

### ADE Service Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | /ade/containerpage | Get container page data |
| PUT | /ade/containerpage | Save container page |
| GET | /ade/configuration | Get ADE configuration for sitemap |
| GET | /ade/sitemap | Get sitemap tree |
| POST | /ade/sitemap/entry | Create sitemap entry |
| GET | /ade/gallery | Get gallery items |

### Workplace BFF Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | /workplace/apps | List workplace applications |
| GET | /workplace/dashboard | Get dashboard data |
| GET | /workplace/explorer | File explorer view |
| GET | /workplace/search | Search content |
