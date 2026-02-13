# OpenCms Microservices Migration Runbook

## Pre-Migration Checklist

- [ ] Backup all databases
- [ ] Document current monolith configuration
- [ ] Verify infrastructure requirements (Docker, Kubernetes or similar)
- [ ] Set up monitoring and alerting
- [ ] Prepare rollback scripts
- [ ] Test migration in staging environment

## Phase 1: Infrastructure Setup

### 1.1 Start Infrastructure Services

```bash
cd microservices/
docker-compose up -d postgres redis zookeeper kafka consul jaeger solr
```

### 1.2 Initialize Databases

```bash
docker exec -i opencms-postgres psql -U opencms < infrastructure/docker/init-databases.sql
```

### 1.3 Start Kong API Gateway

```bash
docker-compose up -d kong-db kong-migration kong
```

### 1.4 Configure Kong Routes

```bash
chmod +x infrastructure/kong/kong-setup.sh
./infrastructure/kong/kong-setup.sh
```

### 1.5 Start Debezium CDC

```bash
docker-compose up -d debezium-connect
curl -X POST http://localhost:8083/connectors \
  -H "Content-Type: application/json" \
  -d @infrastructure/debezium/connector-config.json
```

### 1.6 Verify Infrastructure

```bash
# Check all services are running
docker-compose ps

# Verify Kong
curl http://localhost:8001/status

# Verify Consul
curl http://localhost:8500/v1/catalog/services

# Verify Kafka
docker exec opencms-kafka kafka-topics --list --bootstrap-server localhost:9092

# Verify Jaeger UI
curl http://localhost:16686
```

## Phase 2: Deploy Auth Service

### 2.1 Run Database Migration

Flyway will automatically run migrations on service startup. The migration creates:
- cms_users, cms_groups, cms_groupusers, cms_userdata tables
- cms_organizational_units table
- cms_revoked_tokens table (for JWT token revocation)

### 2.2 Data Migration from Monolith

```sql
-- Export users from monolith
INSERT INTO opencms_auth.cms_users
SELECT user_id, user_name, user_password, user_firstname, user_lastname,
       user_email, user_lastlogin, user_flags, user_ou, user_datecreated
FROM opencms.cms_users;

-- Export groups
INSERT INTO opencms_auth.cms_groups
SELECT group_id, parent_group_id, group_name, group_description,
       group_flags, group_ou
FROM opencms.cms_groups;

-- Export group memberships
INSERT INTO opencms_auth.cms_groupusers
SELECT group_id, user_id, groupuser_flags
FROM opencms.cms_groupusers;

-- Export user data
INSERT INTO opencms_auth.cms_userdata
SELECT user_id, data_key, data_value, data_type
FROM opencms.cms_userdata;
```

### 2.3 Deploy Service

```bash
docker-compose up -d auth-service
```

### 2.4 Shadow Mode Testing

```bash
# Test login against both monolith and new service
# Compare responses for consistency
curl -X POST http://localhost:8081/auth/login \
  -H "Content-Type: application/json" \
  -d '{"userName": "Admin", "password": "admin"}'
```

### 2.5 Switch Traffic

Update Kong route to direct `/auth/*` to the new service:
```bash
curl -X PATCH http://localhost:8001/services/auth-service \
  --data "url=http://auth-service:8081"
```

## Phase 3: Deploy Search Service

### 3.1 Migrate Solr Configuration

Solr is containerized in docker-compose with the `opencms` core.

### 3.2 Deploy Service

```bash
docker-compose up -d search-service
```

### 3.3 Verify Event Subscription

The search service automatically subscribes to:
- `opencms.content.changes` - for content indexing
- `opencms.publish.events` - for post-publish re-indexing
- `opencms.search.commands` - for admin commands

### 3.4 Switch Traffic

```bash
curl -X PATCH http://localhost:8001/services/search-service \
  --data "url=http://search-service:8084"
```

## Phase 4: Deploy Content Service

### 4.1 Data Migration

```sql
-- Migrate VFS structure tables
INSERT INTO opencms_content.cms_offline_structure
SELECT * FROM opencms.cms_offline_structure;

INSERT INTO opencms_content.cms_offline_resources
SELECT * FROM opencms.cms_offline_resources;

INSERT INTO opencms_content.cms_offline_contents
SELECT * FROM opencms.cms_offline_contents;

INSERT INTO opencms_content.cms_offline_properties
SELECT * FROM opencms.cms_offline_properties;

-- Same for online tables
INSERT INTO opencms_content.cms_online_structure
SELECT * FROM opencms.cms_online_structure;

INSERT INTO opencms_content.cms_online_resources
SELECT * FROM opencms.cms_online_resources;

INSERT INTO opencms_content.cms_online_contents
SELECT * FROM opencms.cms_online_contents;

INSERT INTO opencms_content.cms_online_properties
SELECT * FROM opencms.cms_online_properties;
```

### 4.2 Deploy Service

```bash
docker-compose up -d content-service
```

### 4.3 Verify Redis Cache

```bash
docker exec opencms-redis redis-cli KEYS "content:*"
```

### 4.4 Switch Traffic

```bash
curl -X PATCH http://localhost:8001/services/content-service \
  --data "url=http://content-service:8082"
```

## Phase 5: Deploy Publish Service

### 5.1 Deploy Service

```bash
docker-compose up -d publish-service
```

### 5.2 Verify Event Publishing

Create a test publish job and verify events appear on Kafka:
```bash
curl -X POST http://localhost:8083/publish/job \
  -H "Content-Type: application/json" \
  -H "X-User-Id: admin-user-id" \
  -d '{"resourcePaths": ["/sites/default/test.html"]}'
```

### 5.3 Switch Traffic

```bash
curl -X PATCH http://localhost:8001/services/publish-service \
  --data "url=http://publish-service:8083"
```

## Phase 6: Deploy Workplace & ADE Services

### 6.1 Deploy Services

```bash
docker-compose up -d workplace-service ade-service
```

### 6.2 Switch Traffic

```bash
curl -X PATCH http://localhost:8001/services/workplace-service \
  --data "url=http://workplace-service:8085"
curl -X PATCH http://localhost:8001/services/ade-service \
  --data "url=http://ade-service:8087"
```

## Phase 7: Deploy Supporting Services

### 7.1 Migrate Site Data

```sql
-- Manual migration of site configuration from opencms-system.xml
-- Sites are typically configured in XML, not database
-- Parse opencms-system.xml and insert into cms_sites table
```

### 7.2 Deploy Services

```bash
docker-compose up -d site-service module-service
```

### 7.3 Switch Traffic

```bash
curl -X PATCH http://localhost:8001/services/site-service \
  --data "url=http://site-service:8086"
curl -X PATCH http://localhost:8001/services/module-service \
  --data "url=http://module-service:8088"
```

## Rollback Procedures

### Service-Level Rollback

To roll back a single service, redirect traffic back to the monolith:

```bash
# Example: rollback auth service
curl -X PATCH http://localhost:8001/services/auth-service \
  --data "url=http://monolith:8080"
```

### Full Rollback

```bash
# Stop all microservices
docker-compose stop auth-service content-service search-service \
  publish-service workplace-service ade-service site-service module-service

# Route all traffic to monolith
./infrastructure/kong/rollback-to-monolith.sh

# Restore database from backup if needed
pg_restore -h localhost -U opencms -d opencms /backup/opencms_backup.dump
```

### Data Rollback

If data was modified in the new service databases and needs to be synced back:

```bash
# Stop CDC and new services
docker-compose stop debezium-connect

# The monolith's database should still have consistent data
# since CDC was only one-way (monolith → services)

# Restart monolith with original configuration
```

## Monitoring Checklist

### Health Checks

All services expose `/actuator/health` endpoints. Consul performs periodic health checks.

```bash
# Check all service health
for port in 8081 8082 8083 8084 8085 8086 8087 8088; do
  echo "Service on port $port: $(curl -s http://localhost:$port/actuator/health | jq -r .status)"
done
```

### Key Metrics

- **Latency**: Compare response times between monolith and microservices
- **Error rate**: Monitor 5xx responses per service
- **Circuit breaker state**: Monitor Resilience4j circuit breaker state changes
- **Kafka consumer lag**: Ensure event processing keeps up
- **Redis hit rate**: Monitor cache effectiveness
- **Database connections**: Monitor connection pool utilization

### Distributed Tracing

Access Jaeger UI at http://localhost:16686 to trace requests across services.

### Logging

All services use structured logging with correlation IDs. Logs include:
- X-Correlation-Id for request tracking
- Service name for filtering
- Trace ID for distributed tracing correlation

## Post-Migration Validation

1. **Functional Tests**: Execute the existing test suite against the API Gateway
2. **Shadow Mode Comparison**: Run both monolith and services, compare responses
3. **Performance Tests**: Benchmark key operations (login, content read/write, publish)
4. **Data Consistency**: Verify data integrity between service databases
5. **Event Flow**: Confirm all Kafka events are produced and consumed correctly
6. **Cache Behavior**: Verify Redis cache hit rates and TTL behavior
7. **Circuit Breaker**: Test failover to monolith when a service goes down
