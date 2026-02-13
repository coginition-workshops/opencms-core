-- Initialize separate databases for each microservice
-- Following database-per-service pattern for microservices

CREATE DATABASE opencms_auth;
CREATE DATABASE opencms_content;
CREATE DATABASE opencms_publish;
CREATE DATABASE opencms_site;
CREATE DATABASE opencms_module;

-- Grant permissions
GRANT ALL PRIVILEGES ON DATABASE opencms_auth TO opencms;
GRANT ALL PRIVILEGES ON DATABASE opencms_content TO opencms;
GRANT ALL PRIVILEGES ON DATABASE opencms_publish TO opencms;
GRANT ALL PRIVILEGES ON DATABASE opencms_site TO opencms;
GRANT ALL PRIVILEGES ON DATABASE opencms_module TO opencms;
