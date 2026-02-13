#!/bin/bash
# Kong API Gateway Configuration Script
# Configures routes for the Strangler Fig pattern migration
# Routes are added incrementally as services are extracted from the monolith

KONG_ADMIN_URL="${KONG_ADMIN_URL:-http://localhost:8001}"

echo "=== Configuring Kong API Gateway for OpenCms Microservices ==="

# ==================== Service Registrations ====================

# Monolith (existing OpenCms servlet)
curl -s -X POST "$KONG_ADMIN_URL/services" \
  -d name=opencms-monolith \
  -d url=http://host.docker.internal:8080/opencms

# Auth Service
curl -s -X POST "$KONG_ADMIN_URL/services" \
  -d name=auth-service \
  -d url=http://auth-service:8081

# Content Service
curl -s -X POST "$KONG_ADMIN_URL/services" \
  -d name=content-service \
  -d url=http://content-service:8082

# Search Service
curl -s -X POST "$KONG_ADMIN_URL/services" \
  -d name=search-service \
  -d url=http://search-service:8084

# Publish Service
curl -s -X POST "$KONG_ADMIN_URL/services" \
  -d name=publish-service \
  -d url=http://publish-service:8085

# Workplace BFF Service
curl -s -X POST "$KONG_ADMIN_URL/services" \
  -d name=workplace-service \
  -d url=http://workplace-service:8086

# ADE Service
curl -s -X POST "$KONG_ADMIN_URL/services" \
  -d name=ade-service \
  -d url=http://ade-service:8087

# Site Service
curl -s -X POST "$KONG_ADMIN_URL/services" \
  -d name=site-service \
  -d url=http://site-service:8088

# Module Service
curl -s -X POST "$KONG_ADMIN_URL/services" \
  -d name=module-service \
  -d url=http://module-service:8089

# ==================== Route Definitions ====================

# Auth routes
curl -s -X POST "$KONG_ADMIN_URL/services/auth-service/routes" \
  -d "name=auth-routes" \
  -d "paths[]=/api/v1/auth" \
  -d "strip_path=false"

# Content routes
curl -s -X POST "$KONG_ADMIN_URL/services/content-service/routes" \
  -d "name=content-routes" \
  -d "paths[]=/api/v1/content" \
  -d "strip_path=false"

# Search routes
curl -s -X POST "$KONG_ADMIN_URL/services/search-service/routes" \
  -d "name=search-routes" \
  -d "paths[]=/api/v1/search" \
  -d "strip_path=false"

# Solr proxy route (backward compatible)
curl -s -X POST "$KONG_ADMIN_URL/services/search-service/routes" \
  -d "name=solr-proxy-routes" \
  -d "paths[]=/solr" \
  -d "strip_path=false"

# Publish routes
curl -s -X POST "$KONG_ADMIN_URL/services/publish-service/routes" \
  -d "name=publish-routes" \
  -d "paths[]=/api/v1/publish" \
  -d "strip_path=false"

# Workplace BFF routes
curl -s -X POST "$KONG_ADMIN_URL/services/workplace-service/routes" \
  -d "name=workplace-routes" \
  -d "paths[]=/api/v1/workplace" \
  -d "strip_path=false"

# ADE routes
curl -s -X POST "$KONG_ADMIN_URL/services/ade-service/routes" \
  -d "name=ade-routes" \
  -d "paths[]=/api/v1/ade" \
  -d "strip_path=false"

# Site management routes
curl -s -X POST "$KONG_ADMIN_URL/services/site-service/routes" \
  -d "name=site-routes" \
  -d "paths[]=/api/v1/sites" \
  -d "strip_path=false"

# Module management routes
curl -s -X POST "$KONG_ADMIN_URL/services/module-service/routes" \
  -d "name=module-routes" \
  -d "paths[]=/api/v1/modules" \
  -d "strip_path=false"

# Monolith fallback (catch-all, lowest priority)
curl -s -X POST "$KONG_ADMIN_URL/services/opencms-monolith/routes" \
  -d "name=monolith-fallback" \
  -d "paths[]=/opencms" \
  -d "strip_path=false" \
  -d "regex_priority=0"

# ==================== Plugin Configuration ====================

# JWT auth plugin (global)
curl -s -X POST "$KONG_ADMIN_URL/plugins" \
  -d "name=jwt" \
  -d "config.uri_param_names=jwt" \
  -d "config.header_names=Authorization"

# Rate limiting
curl -s -X POST "$KONG_ADMIN_URL/plugins" \
  -d "name=rate-limiting" \
  -d "config.minute=1000" \
  -d "config.policy=redis" \
  -d "config.redis_host=redis" \
  -d "config.redis_port=6379"

# Request correlation ID
curl -s -X POST "$KONG_ADMIN_URL/plugins" \
  -d "name=correlation-id" \
  -d "config.header_name=X-Correlation-Id" \
  -d "config.generator=uuid" \
  -d "config.echo_downstream=true"

# Request/Response logging
curl -s -X POST "$KONG_ADMIN_URL/plugins" \
  -d "name=file-log" \
  -d "config.path=/tmp/kong-access.log"

# CORS
curl -s -X POST "$KONG_ADMIN_URL/plugins" \
  -d "name=cors" \
  -d "config.origins[]=*" \
  -d "config.methods[]=GET" \
  -d "config.methods[]=POST" \
  -d "config.methods[]=PUT" \
  -d "config.methods[]=DELETE" \
  -d "config.methods[]=OPTIONS" \
  -d "config.headers[]=Authorization" \
  -d "config.headers[]=Content-Type" \
  -d "config.headers[]=X-Correlation-Id" \
  -d "config.exposed_headers[]=X-Correlation-Id" \
  -d "config.credentials=true" \
  -d "config.max_age=3600"

echo ""
echo "=== Kong API Gateway configuration complete ==="
echo "Proxy: http://localhost:8000"
echo "Admin: http://localhost:8001"
echo "Manager: http://localhost:8002"
