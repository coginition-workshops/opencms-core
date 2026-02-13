# OpenCms Servlet Monolith to Microservices Migration Playbook

## Table of Contents

1. [Executive Summary](#1-executive-summary)
2. [Architecture Overview](#2-architecture-overview)
3. [Phase 1: Shared Infrastructure](#3-phase-1-shared-infrastructure)
4. [Phase 2: Content Delivery Service](#4-phase-2-content-delivery-service)
5. [Phase 3: GWT RPC Service](#5-phase-3-gwt-rpc-service)
6. [Phase 4: Workplace UI Service](#6-phase-4-workplace-ui-service)
7. [Phase 5: Error Handling Service](#7-phase-5-error-handling-service)
8. [Phase 6: Data Layer Strategy](#8-phase-6-data-layer-strategy)
9. [Phase 7: API Gateway](#9-phase-7-api-gateway)
10. [Phase 8: Service Initialization](#10-phase-8-service-initialization)
11. [Patterns and Best Practices](#11-patterns-and-best-practices)
12. [Architectural Decisions](#12-architectural-decisions)

---

## 1. Executive Summary

This playbook documents the migration of the OpenCms servlet monolith to a microservices architecture. The OpenCms system is a Java-based content management system built on a traditional servlet architecture where a single `OpenCmsServlet` handles all content delivery requests through a monolithic `OpenCmsCore` singleton.

### Original Architecture

The monolith consists of:

- **OpenCmsServlet** (`/opencms/*`): Main servlet handling all content delivery via `doGet()` (lines 316-370)
- **CmsUIServlet** (`/workplace/*`): Vaadin-based workplace UI servlet
- **OpenCmsServletErrorHandler** (`/opencms-errorhandler/*`): Error handling servlet
- **OpenCmsCore**: Singleton managing 30+ manager components, all shared state, and all request processing

### Migration Goals

1. Decompose the monolith into independently deployable services
2. Externalize thread-local state to distributed context
3. Replace singleton access patterns with service discovery
4. Preserve 100% of existing functionality
5. Enable independent scaling and deployment of services

### Services Created

| Service | Package | Replaces |
|---------|---------|----------|
| Authentication Service | `shared.auth` | `OpenCmsCore.initCmsObject()` |
| Configuration Service | `shared.config` | `OpenCmsCore.getConfigurationManager()` |
| Event Bus Service | `shared.events` | `CmsEventManager` |
| Service Registry | `shared.registry` | `OpenCmsCore.getInstance().getXxxManager()` |
| Content Delivery Service | `content` | `OpenCmsCore.showResource()` |
| GWT RPC Service | `gwtrpc` | `OpenCmsCore.invokeGwtService()` |
| Workplace UI Service | `workplace` | `CmsUIServlet.service()` |
| Error Handling Service | `error` | `OpenCmsServletErrorHandler` |
| Data Layer Service | `data` | `CmsSecurityManager` singleton access |
| API Gateway | `gateway` | `web.xml` mappings + `doGet()` routing |
| Service Initializer | `init` | `afterUpgradeRunlevel()` |

---

## 2. Architecture Overview

### Original Monolith Request Flow

```
HTTP Request
    |
    v
web.xml servlet mapping
    |
    +-- /opencms/*  --> OpenCmsServlet.doGet()
    |                      |
    |                      +-- path.startsWith("/handleBuiltinService/")
    |                      |       --> OpenCmsCore.invokeBuiltinService()
    |                      |
    |                      +-- path.startsWith("/handle")
    |                      |       --> OpenCmsServlet.invokeHandler()
    |                      |
    |                      +-- path.endsWith(".gwt")
    |                      |       --> OpenCmsCore.invokeGwtService()
    |                      |
    |                      +-- default
    |                              --> OpenCmsCore.showResource()
    |
    +-- /workplace/* --> CmsUIServlet.service()
    |
    +-- /opencms-errorhandler/* --> OpenCmsServletErrorHandler.doGet()
```

### Microservices Architecture

```
HTTP Request
    |
    v
API Gateway (CmsApiGatewayService)
    |
    +-- Route matching (replaces web.xml + doGet() routing)
    |
    +-- /opencms/*                --> Content Delivery Service
    +-- *.gwt                     --> GWT RPC Service
    +-- /workplace/*              --> Workplace UI Service
    +-- /opencms-errorhandler/*   --> Error Handling Service
    +-- /handleBuiltinService/*   --> Content Delivery Service (built-in)

Shared Infrastructure:
    +-- Authentication Service (replaces initCmsObject)
    +-- Configuration Service (replaces CmsConfigurationManager)
    +-- Event Bus Service (replaces CmsEventManager)
    +-- Service Registry (replaces OpenCmsCore singleton)
    +-- Data Layer Service (replaces CmsSecurityManager singleton)
```

### Thread-Local State Externalization

The monolith used thread-local stacks to track request context:

```java
// OpenCmsServlet.java lines 241-248
private static final ThreadLocal<Stack<HttpServletRequest>> currentRequestStack;
private static final ThreadLocal<Stack<RequestCache>> requestCacheStack;
```

In the microservices architecture, request context is passed via HTTP headers:

| Header | Replaces |
|--------|----------|
| `X-Opencms-Auth-Token` | Session cookie + `CmsSessionManager` |
| `X-Opencms-Auth-User` | `CmsRequestContext.getCurrentUser()` |
| `X-Opencms-Site-Root` | `CmsRequestContext.getSiteRoot()` |
| `X-Opencms-Project` | `CmsRequestContext.getCurrentProject()` |
| `X-Opencms-Request-Uri` | `CmsRequestContext.getUri()` |

---

## 3. Phase 1: Shared Infrastructure

### 3.1 Authentication Service

**File**: `src/org/opencms/microservices/shared/auth/CmsAuthenticationService.java`

**What it replaces**: The authentication flow in `OpenCmsCore.initCmsObject()` (lines 1248-1335).

**Original authentication flow**:

```java
// OpenCmsCore.java lines 1248-1335
protected CmsObject initCmsObject(HttpServletRequest req, HttpServletResponse res)
throws IOException, CmsException {
    // Step 1: Try session restore
    CmsObject cms = initCmsObjectFromSession(req);
    if (cms != null) return cms;

    // Step 2: Try authorization handler
    if (allowPrivilegedLogin) {
        cms = m_authorizationHandler.initCmsObject(req);
        if (cms != null) return cms;
    }

    // Step 3: Fall back to Guest user
    cms = initCmsObject(req, res, getDefaultUsers().getUserGuest(), ...);
    return cms;
}
```

**Microservice replacement**:

```java
// CmsAuthenticationService.java
public CmsObject authenticateRequest(HttpServletRequest req, HttpServletResponse res) {
    // Step 1: Check for service token (inter-service calls)
    String token = req.getHeader(HEADER_AUTH_TOKEN);
    if (token != null) {
        CmsTokenInfo tokenInfo = validateToken(token);
        if (tokenInfo != null) {
            return createCmsObjectFromToken(tokenInfo);
        }
    }

    // Step 2: Delegate to original 3-step auth chain
    CmsObject cms = initCmsObjectFromOriginalChain(req, res);
    //   2a. Session restore via CmsSessionManager.getSessionInfo(req)
    //   2b. Authorization handler via OpenCms.getAuthorizationHandler().initCmsObject(req)
    //   2c. Guest fallback with site root from matchRequest()

    // Step 3: Generate token for future inter-service calls
    String newToken = generateToken(cms);
    res.setHeader(HEADER_AUTH_TOKEN, newToken);
    return cms;
}
```

**Key transformation**: The authentication service replicates the full 3-step auth chain from `OpenCmsCore.initCmsObject(req, res)` (lines 1248-1335): session restore, authorization handler, and Guest fallback. This preserves HTTP Basic auth, persistent login cookies, and session-based auth. Tokens are SHA-256 hashed (with `RuntimeException` on algorithm unavailability per JCA spec) and cached in a `ConcurrentHashMap` with 30-minute expiry. Token uniqueness uses an `AtomicLong` counter instead of `System.currentTimeMillis()` to prevent collisions.

**Token lifecycle management**: A `ScheduledExecutorService` (single daemon thread) runs `cleanupExpiredTokens()` every 5 minutes to prevent memory leaks. The executor is shut down via `CmsAuthenticationService.shutdown()`, called from `CmsServiceInitializer.shutdownAll()`.

### 3.2 Configuration Service

**File**: `src/org/opencms/microservices/shared/config/CmsConfigurationService.java`

**What it replaces**: Direct access to `OpenCmsCore.getConfigurationManager()` and various `OpenCms.getXxx()` static methods.

**Original pattern** (used throughout the codebase):

```java
OpenCms.getSystemInfo().getVersion()
OpenCms.getDefaultUsers().getUserAdmin()
OpenCms.getDefaultFiles()
```

**Microservice replacement**:

```java
CmsConfigurationService.getInstance().getServerVersion()
CmsConfigurationService.getInstance().getGlobalConfig("default.user.admin")
CmsConfigurationService.getInstance().getDefaultFiles()
```

The configuration service also supports service-specific configuration scoping, allowing each microservice to have its own overrides while sharing global defaults.

### 3.3 Event Bus Service

**File**: `src/org/opencms/microservices/shared/events/CmsEventBusService.java`

**What it replaces**: `CmsEventManager` (accessed via `OpenCmsCore.getEventManager()`).

**Original event pattern**:

```java
// Synchronous in-process event dispatch
OpenCms.addCmsEventListener(listener, new int[]{I_CmsEventListener.EVENT_PUBLISH_PROJECT});
OpenCms.fireCmsEvent(new CmsEvent(I_CmsEventListener.EVENT_PUBLISH_PROJECT, data));
```

**Microservice replacement**:

```java
// Register with service context
CmsEventBusService.getInstance().registerListener("content-delivery", listener, eventTypes);

// Fire with delivery mode control
CmsEventBusService.getInstance().fireEvent(event, EventDeliveryMode.ASYNCHRONOUS);

// Target specific service
CmsEventBusService.getInstance().fireEventToService(event, "workplace-ui");
```

The event bus supports three delivery modes:
- **SYNCHRONOUS**: Same as original monolith behavior (for intra-service events)
- **ASYNCHRONOUS**: Queued delivery for cross-service events
- **FIRE_AND_FORGET**: Non-blocking delivery

### 3.4 Service Registry

**File**: `src/org/opencms/microservices/shared/registry/CmsServiceRegistry.java`

**What it replaces**: The `OpenCmsCore.getInstance().getXxxManager()` singleton access pattern.

**Original pattern**:

```java
OpenCmsCore.getInstance().getADEManager()
OpenCmsCore.getInstance().getSiteManager()
OpenCmsCore.getInstance().getSecurityManager()
```

**Microservice replacement**:

```java
CmsServiceRegistry.getInstance().lookup("content-delivery")
CmsServiceRegistry.getInstance().lookupAvailable("gwt-rpc")
CmsServiceRegistry.getInstance().areDependenciesMet("workplace-ui")
```

The registry provides:
- Service registration with endpoint URLs
- Health status tracking (STARTING, HEALTHY, DEGRADED, UNHEALTHY, STOPPING, STOPPED)
- Dependency tracking between services
- System-wide health checks

---

## 4. Phase 2: Content Delivery Service

**File**: `src/org/opencms/microservices/content/CmsContentDeliveryService.java`

**What it replaces**: `OpenCmsCore.showResource()` (lines 2262-2357).

### Original showResource() Flow

```java
// OpenCmsCore.java lines 2262-2357
protected void showResource(HttpServletRequest req, HttpServletResponse res) {
    CmsObject cms = initCmsObject(req, res);          // Authentication
    String uri = cms.getRequestContext().getUri();

    // Validation: reject /sites/ prefix in online project
    if (cms.getRequestContext().getCurrentProject().isOnlineProject()) {
        if (uri.startsWith(CmsWorkplace.VFS_PATH_SITES)) {
            throw new CmsVfsResourceNotFoundException(...);
        }
        // Static export redirect check
        if (OpenCms.getStaticExportManager().isExportLink(cms, uri)) {
            res.sendRedirect(m_linkManager.getOnlineLink(cms, uri));
            return;
        }
    }

    // Site alias redirect handling
    // ... (lines 2291-2315)

    // Resource initialization
    CmsResource resource = initResource(cms, uri, req, res);

    // Alternative CmsObject for resource init handlers
    Object altCms = cms.getRequestContext().removeAttribute(ATTR_ALTERNATIVE_CMS_OBJECT);
    CmsObject cmsForLoad = (altCms instanceof CmsObject) ? (CmsObject)altCms : cms;

    // Resource loading
    m_resourceManager.loadResource(cmsForLoad, resource, req, res);

    // Session update
    m_sessionManager.updateSessionInfo(cms, req);
}
```

### Microservice Implementation

The content delivery service preserves the exact same flow but uses the authentication service instead of direct `initCmsObject()` calls, and receives configuration from the configuration service.

Key preserved behaviors:
1. **Site path validation**: Paths starting with `/sites/` are rejected in online project
2. **Static export redirect**: Export links trigger HTTP redirect
3. **Alias redirect handling**: Temporary (302) and permanent (301) redirects for site aliases
4. **Resource init handlers**: `I_CmsResourceInit` chain preserved
5. **Alternative CmsObject**: Resource init handlers can substitute a different CmsObject
6. **Session tracking**: Session info updated after resource load
7. **Force absolute links**: `checkForceAbsoluteLinks()` replicates `OpenCmsCore.checkForceAbsoluteLinks()` (lines 2822-2840), checking the `__forceAbsoluteLinks` request parameter and reading the `links.forceabsolute.enabled` property
8. **Security exception handling**: `CmsSecurityException` returns 401 for guest users (unauthorized) and 403 for authenticated users (forbidden), matching the original `errorHandling()` behavior

---

## 5. Phase 3: GWT RPC Service

**File**: `src/org/opencms/microservices/gwtrpc/CmsGwtRpcService.java`

**What it replaces**: `OpenCmsCore.invokeGwtService()` (lines 2174-2241).

### Original invokeGwtService() Flow

```java
// OpenCmsCore.java lines 2174-2241
protected void invokeGwtService(String serviceName, HttpServletRequest req,
    HttpServletResponse res, ServletConfig servletConfig) {

    CmsObject cms = initCmsObject(req, res);
    CmsGwtService rpcService = getGwtService(serviceName, servletConfig);
    rpcService.checkPermissions(cms);

    // Parse RPC context header
    String rpcContextStr = req.getHeader("X-OcmsRpcContext");
    JSONObject rpcContext = new JSONObject(rpcContextStr);
    String pageIdStr = rpcContext.optString(CmsGwtConstants.RpcContext.PAGE_ID);

    // Resolve page ID to resource
    if (CmsUUID.isValidUUID(pageIdStr)) {
        CmsResource page = cms.readResource(new CmsUUID(pageIdStr), CmsResourceFilter.IGNORE_EXPIRATION);
        cms.getRequestContext().setUri(cms.getSitePath(page));
        cms.getRequestContext().setAttribute(ATTRIBUTE_ADE_CONTEXT_PATH, page.getRootPath());
    }

    rpcService.setCms(cms);
    rpcService.service(req, res);
    m_sessionManager.updateSessionInfo(cms, req, rpcService.isBroadcastCall());
}
```

### Key Header: X-OcmsRpcContext

The `X-OcmsRpcContext` header is critical for GWT RPC calls from the container page editor. It contains a JSON object with a `PAGE_ID` field that identifies the container page being edited. This page ID is resolved to a `CmsResource` to set the correct URI context for all RPC operations.

### Permission Model

The GWT RPC service preserves the permission checking from the original:
- `rpcService.checkPermissions(cms)` validates the user has the required role
- `CmsRoleViolationException` results in HTTP 401 Unauthorized
- Other exceptions result in HTTP 500 Internal Server Error

---

## 6. Phase 4: Workplace UI Service

**File**: `src/org/opencms/microservices/workplace/CmsWorkplaceUiService.java`

**What it replaces**: `CmsUIServlet.service()` (lines 317-394).

### Original CmsUIServlet.service() Flow

```java
// CmsUIServlet.java lines 317-394
protected void service(HttpServletRequest request, HttpServletResponse response) {
    CmsRequestUtil.disableCrossSiteFrameEmbedding(response);

    // Pass through VAADIN static resources
    if (request.getRequestURI().contains("/VAADIN")) {
        super.service(request, response);
        return;
    }

    // Runlevel check (same as OpenCmsServlet)
    int runlevel = OpenCmsCore.getInstance().getRunLevel();
    if (runlevel != OpenCms.RUNLEVEL_4_SERVLET_ACCESS) { ... }

    // Workplace site validation
    if ((OpenCms.getSiteManager().getSites().size() > 1)
        && !OpenCms.getSiteManager().isWorkplaceRequest(request)) {
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
        return;
    }

    // CMS context initialization
    OpenCmsCore.getInstance().initCmsContextForUI(request, response, this);
    super.service(request, response);
    OpenCms.getSessionManager().updateSessionInfo(getCmsObject(), request, isHeartbeatRequest(request));
}
```

### Key Security Check

The workplace site validation prevents accessing the workplace from content delivery sites. This is critical in multi-site configurations where different domains serve different sites. The workplace must only be accessible from the configured workplace server.

### Thread-Local Replacement

The original `CmsUIServlet` stored the `CmsObject` in a `ThreadLocal`:
```java
private ThreadLocal<CmsObject> m_perThreadCmsObject;
```

In the microservice, the `CmsObject` is stored as a request attribute (`org.opencms.microservices.workplace.CmsObject`) and the request is forwarded to the original CmsUIServlet via `RequestDispatcher.forward()`. This preserves the Vaadin servlet lifecycle while allowing the microservice to handle cross-cutting concerns (authentication, session updates, workplace site validation). The forwarding strategy tries a named dispatcher (`CmsUIServlet`) first, then falls back to path-based dispatch at `/workplace/*`.

---

## 7. Phase 5: Error Handling Service

**File**: `src/org/opencms/microservices/error/CmsErrorHandlingService.java`

**What it replaces**: `OpenCmsServletErrorHandler` and `OpenCmsCore.errorHandling()`.

### Error Sources in the Monolith

1. **Servlet container errors**: Configured in `web.xml`:
   ```xml
   <error-page>
       <error-code>404</error-code>
       <location>/opencms-errorhandler/handle404</location>
   </error-page>
   ```

2. **showResource() errors**: Caught in the try/catch in `showResource()` and delegated to `errorHandling()`

3. **GWT RPC errors**: Caught in `invokeGwtService()` with specific handling for `CmsRoleViolationException`

### VFS Error Page Loading

The `openErrorHandler()` method now implements the full logic from `OpenCmsServlet.openErrorHandler()` (lines 515-560):

1. Store error code in request attribute (`CmsRequestUtil.ATTRIBUTE_ERRORCODE`)
2. Create a Guest `CmsObject` and set the secure request flag
3. Set the URI to the handler path (`/system/handler/handle{errorCode}.html`)
4. Read the error page file from VFS via `cms.readFile(handlerUri, CmsResourceFilter.IGNORE_EXPIRATION)`
5. Load the resource via `OpenCms.getResourceManager().loadResource()`
6. Fall back to `res.sendError(errorCode)` if VFS loading fails

### Error Classification

| Exception Type | HTTP Status | Condition |
|---------------|-------------|-----------|
| `CmsVfsResourceNotFoundException` | 404 | Resource not found in VFS |
| `CmsSecurityException` (guest user) | 401 | Unauthorized access by guest |
| `CmsSecurityException` (auth user) | 403 | Forbidden access by authenticated user |
| `CmsRoleViolationException` | 401 | Missing required role |
| `ServletException` (Jasper) | 500 | JSP compilation error |
| Other exceptions | 500 | Internal server error |

### Static Export Error Handling

For 404 errors, the error handler checks if the requested resource should be statically exported. If export data exists, the resource is exported on-the-fly and served. This preserves the "export on demand" pattern from the original monolith.

---

## 8. Phase 6: Data Layer Strategy

**File**: `src/org/opencms/microservices/data/CmsDataLayerService.java`

### Monolith Data Access Pattern

In the monolith, all database access follows a single path:

```
CmsObject → CmsSecurityManager → CmsDriverManager → SQL Drivers
```

The `CmsSecurityManager` is a singleton initialized once in `OpenCmsCore.initConfiguration()`:

```java
// OpenCmsCore.java lines 1726-1730
m_securityManager = CmsSecurityManager.newInstance(
    m_configurationManager,
    systemConfiguration.getRuntimeInfoFactory(),
    m_publishEngine);
```

### Microservice Data Strategies

#### Strategy 1: Shared Database with Per-Service CmsObject Pools

Each service gets its own admin `CmsObject` (similar to `m_configAdminCms` in the monolith). This allows services to create request-scoped `CmsObject` instances without going through the full authentication flow for internal operations.

```java
// Data layer creates per-service admin CmsObjects
CmsObject adminCms = OpenCms.initCmsObject(OpenCms.getDefaultUsers().getUserAdmin());
adminCms.getRequestContext().setSiteRoot("/");
config.setAdminCms(adminCms);
```

#### Strategy 2: Cache Coordination via Event Bus

The monolith uses in-process caches (`CmsFlexCache`, `CmsVfsMemoryObjectCache`). In the microservices architecture, cache invalidation is coordinated through the event bus:

```java
// When content changes, fire event to all services
CmsEventBusService.getInstance().fireEvent(
    new CmsEvent(I_CmsEventListener.EVENT_CLEAR_CACHES, data),
    EventDeliveryMode.ASYNCHRONOUS);
```

#### Strategy 3: Connection Pool Configuration

Each service can configure its own connection pool settings:

```java
CmsServiceDataConfig config = dataLayer.registerService("content-delivery");
config.setMaxPoolSize(20);
config.setWriteAccess(false);  // Read-only for content delivery
```

---

## 9. Phase 7: API Gateway

**File**: `src/org/opencms/microservices/gateway/CmsApiGatewayService.java`

### web.xml to Gateway Route Mapping

The original `web.xml` servlet mappings (lines 286-329) are converted to gateway route definitions:

| web.xml Pattern | Servlet | Gateway Route | Target Service | Priority |
|----------------|---------|---------------|----------------|----------|
| `/opencms/*` | OpenCmsServlet | `/opencms/*` | content-delivery | 10 |
| `/workplace/*` | CmsUIServlet | `/workplace/*` | workplace-ui | 70 |
| `/workplace/sitemap/*` | CmsSitemapServlet | `/workplace/sitemap/*` | workplace-ui | 75 |
| `/workplace/dialogs/*` | CmsDialogServlet | `/workplace/dialogs/*` | workplace-ui | 74 |
| `/workplace/errorpage/*` | CmsErrorServlet | `/workplace/errorpage/*` | error-handling | 73 |
| `/opencms-errorhandler/*` | ErrorHandler | `/opencms-errorhandler/*` | error-handling | 60 |

### OpenCmsServlet.doGet() Path Routing

The `if/else` chain in `doGet()` (lines 348-364) is converted to priority-based route matching:

```java
// Original (OpenCmsServlet.java lines 348-364)
String path = OpenCmsCore.getPathInfo(req);
if (path.startsWith(HANDLE_BUILTIN_SERVICE)) {
    OpenCmsCore.getInstance().invokeBuiltinService(remainder, req, res);
} else if (path.startsWith(HANDLE_PATH)) {
    invokeHandler(req, res);
} else if (path.endsWith(HANDLE_GWT)) {
    OpenCmsCore.getInstance().invokeGwtService(serviceName, req, res, getServletConfig());
} else {
    OpenCmsCore.getInstance().showResource(req, res);
}

// Microservice equivalent
CmsRouteDefinition route = findRoute(path, requestUri);
dispatchToService(route, path, req, res, servletConfig);
```

Route matching uses **pathInfo only** (not the full requestUri) to prevent false matches from context paths, consistent with the original monolith's `doGet()` routing.

Route priority ensures the same matching order:
1. `/handleBuiltinService/*` (priority 100) - matches first
2. `/handle*` (priority 90)
3. `*.gwt` (priority 80) - suffix match
4. `/opencms/*` (priority 10) - default fallback

### Path-Based Sub-Routing within SERVICE_CONTENT

The `SERVICE_CONTENT` route target handles three distinct path patterns with sub-routing:

- **`/handleBuiltinService/*`**: Invokes `OpenCmsCore.invokeBuiltinService()` via reflection (since the method is protected), passing the remaining path after the prefix
- **`/handle*`** (non-builtin): Delegates to `CmsErrorHandlingService` for handler-based requests
- **Otherwise**: Standard content delivery via `CmsContentDeliveryService.handleRequest()`

### Health-Aware Routing

The gateway checks service health before routing:

```java
CmsServiceInfo serviceInfo = CmsServiceRegistry.getInstance().lookupAvailable(targetService);
if (serviceInfo == null) {
    res.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
    return;
}
```

---

## 10. Phase 8: Service Initialization

**File**: `src/org/opencms/microservices/init/CmsServiceInitializer.java`

### Original Initialization Sequence

The monolith initializes in a strict sequence:

```
OpenCmsCore() constructor         → Runlevel 1
    ↓
initConfiguration()               → Loads XML configs, initializes 20+ managers
    ↓
upgradeRunlevel()                 → Runlevel 4 (servlet access)
    ↓
afterUpgradeRunlevel()            → Final initialization
    ↓
initServlet()                     → Register request handler, startup complete
```

The `afterUpgradeRunlevel()` method (lines 2724-2811) performs:

```java
// OpenCmsCore.java lines 2724-2811
protected void afterUpgradeRunlevel() {
    m_securityManager.readLocks();                    // Read persistent locks
    // ... initialize admin CmsObject ...
    m_adeManager = new CmsADEManager(...);            // ADE manager
    m_adeManager.initialize();
    m_templateContextManager = new CmsTemplateContextManager(...);
    m_workflowManager.initialize(...);
    m_workplaceAppManager = new CmsWorkplaceAppManager(...);
    m_workplaceAppManager.loadApps();
    // ... spellcheck, folder trackers ...
    m_publishManager.startPublishing();               // Start publish engine
    // Start/stop handlers via ServiceLoader
    for (I_CmsStartStopHandler handler : ServiceLoader.load(I_CmsStartStopHandler.class)) {
        handler.startup(new CmsStartStopEvent(adminCms));
    }
}
```

### Microservice Initialization Order

The service initializer respects dependencies:

```
1. Service Registry        (independent)
2. Configuration Service   (independent)
3. Event Bus Service       (independent)
4. Authentication Service  (depends on: config)
5. Data Layer Service      (depends on: config)
6. Content Delivery        (depends on: auth, config, data)
7. GWT RPC Service         (depends on: auth)
8. Workplace UI Service    (depends on: auth, config)
9. Error Handling Service  (depends on: auth)
10. API Gateway            (depends on: all services)
```

Each step is tracked with timing and error information:

```java
CmsInitStep step = new CmsInitStep("Content Delivery Service", () -> {
    CmsContentDeliveryService.getInstance().initialize();
});
step.execute();
// step.isCompleted(), step.isFailed(), step.getTimeTaken()
```

### Graceful Shutdown

The shutdown sequence reverses the initialization order, preserving the monolith's shutdown logic from `OpenCmsCore.shutDown()` (lines 2357-2564).

Shutdown order:
1. **Authentication Service**: `CmsAuthenticationService.getInstance().shutdown()` stops the scheduled token cleanup executor
2. **Event Bus Service**: `CmsEventBusService.getInstance().stop()` stops async event delivery
3. **Service Registry**: All services marked as STOPPING, then STOPPED and unregistered

---

## 11. Patterns and Best Practices

### Pattern 1: Singleton to Service Registry

**Problem**: The monolith uses `OpenCmsCore.getInstance().getXxxManager()` extensively.

**Solution**: Replace with service registry lookups.

```java
// Before (monolith)
OpenCmsCore.getInstance().getADEManager().doSomething();

// After (microservice)
CmsServiceRegistry.getInstance().lookup("ade-manager").getEndpointUrl();
```

### Pattern 2: Thread-Local to Request Headers

**Problem**: Thread-local stacks (`currentRequestStack`, `requestCacheStack`) don't work across service boundaries.

**Solution**: Pass context via HTTP headers.

```java
// Before (monolith)
OpenCmsServlet.currentRequestStack.push(req);
try {
    // ... request processing ...
} finally {
    OpenCmsServlet.currentRequestStack.pop();
}

// After (microservice)
Map<String, String> headers = authService.extractAuthHeaders(cms);
// Headers contain: X-Opencms-Auth-Token, X-Opencms-Auth-User, etc.
```

### Pattern 3: Synchronous Events to Async Event Bus

**Problem**: `CmsEventManager.fireCmsEvent()` is synchronous and in-process.

**Solution**: Event bus with delivery mode selection.

```java
// Intra-service (synchronous, same as monolith)
eventBus.fireEvent(event, EventDeliveryMode.SYNCHRONOUS);

// Cross-service (asynchronous)
eventBus.fireEvent(event, EventDeliveryMode.ASYNCHRONOUS);
```

### Pattern 4: web.xml Routing to Gateway Routes

**Problem**: Servlet container routing via `web.xml` is static and monolithic.

**Solution**: Dynamic route definitions with priority-based matching.

```java
// web.xml mapping
<servlet-mapping>
    <servlet-name>OpenCmsServlet</servlet-name>
    <url-pattern>/opencms/*</url-pattern>
</servlet-mapping>

// Gateway route
new CmsRouteDefinition("/opencms/*", SERVICE_CONTENT, 10, false, "Content delivery");
```

### Pattern 5: Monolithic Init to Phased Startup

**Problem**: The monolith's `initConfiguration()` initializes everything in one method.

**Solution**: Dependency-ordered initialization with health tracking.

```java
// Monolith: one big method
OpenCmsCore.initConfiguration(servletContext);

// Microservice: phased with tracking
initializer.initializeAll();
// Each step: tracked, timed, with error handling
```

### Pattern 6: Session-Based Auth to Token-Based Auth

**Problem**: `CmsSessionManager` requires in-process session storage.

**Solution**: Token-based authentication for inter-service calls.

```java
// Monolith: session-based
CmsObject cms = initCmsObjectFromSession(req);

// Microservice: token-based
String token = req.getHeader("X-Opencms-Auth-Token");
CmsTokenInfo info = authService.validateToken(token);
```

---

## 12. Architectural Decisions

### Decision 1: In-Process vs. Network-Separated Services

**Choice**: In-process service boundaries (same JVM) with the architecture supporting future network separation.

**Rationale**: OpenCms has deep coupling between components (e.g., `CmsObject` is not serializable). Full network separation would require serializing all VFS operations. The in-process approach provides the architectural benefits (modularity, clear boundaries, independent testability) while avoiding the complexity of distributed transactions.

**Tradeoff**: Services share the same JVM heap, so memory isolation is not achieved. However, the service registry and health monitoring still provide operational benefits.

### Decision 2: Token Cache vs. Distributed Session Store

**Choice**: In-memory `ConcurrentHashMap` for token cache with 30-minute expiry.

**Rationale**: Matches the existing session timeout in `web.xml` (30 minutes). A distributed cache (Redis, etc.) would add infrastructure complexity. The in-memory cache works well for the in-process deployment model and can be replaced with a distributed cache when services are truly separated.

### Decision 3: Synchronous Event Delivery Default

**Choice**: Default to synchronous event delivery, with async available for cross-service events.

**Rationale**: Many existing event handlers have side effects that must complete before the triggering operation returns (e.g., cache invalidation on publish). Changing to async by default would break these semantics. The explicit delivery mode selection allows gradual migration.

### Decision 4: Gateway Pattern vs. Service Mesh

**Choice**: Application-level API gateway rather than infrastructure-level service mesh.

**Rationale**: The gateway preserves the exact routing semantics of the original `web.xml` + `doGet()` routing, including the priority-based path matching. A service mesh would require external configuration and would not easily replicate the path-based routing logic.

### Decision 5: Shared Database vs. Database per Service

**Choice**: Shared database with per-service `CmsObject` pools.

**Rationale**: OpenCms uses a single database with tightly coupled tables (e.g., `CMS_ONLINE_RESOURCES`, `CMS_OFFLINE_STRUCTURE_PROPERTIES`). Splitting the database would require replicating the entire VFS across services. The per-service `CmsObject` pool provides logical isolation while sharing the physical database.

---

## Appendix A: File Inventory

| File | Lines | Phase |
|------|-------|-------|
| `shared/auth/CmsAuthenticationService.java` | ~460 | Phase 1 |
| `shared/config/CmsConfigurationService.java` | ~290 | Phase 1 |
| `shared/events/CmsEventBusService.java` | ~370 | Phase 1 |
| `shared/registry/CmsServiceRegistry.java` | ~370 | Phase 1 |
| `content/CmsContentDeliveryService.java` | ~350 | Phase 2 |
| `gwtrpc/CmsGwtRpcService.java` | ~230 | Phase 3 |
| `workplace/CmsWorkplaceUiService.java` | ~317 | Phase 4 |
| `error/CmsErrorHandlingService.java` | ~393 | Phase 5 |
| `data/CmsDataLayerService.java` | ~290 | Phase 6 |
| `gateway/CmsApiGatewayService.java` | ~548 | Phase 7 |
| `init/CmsServiceInitializer.java` | ~440 | Phase 8 |

## Appendix B: Original Source References

| Component | File | Lines |
|-----------|------|-------|
| Main servlet routing | `OpenCmsServlet.java` | 316-370 |
| Content delivery | `OpenCmsCore.java` | 2262-2357 |
| GWT RPC invocation | `OpenCmsCore.java` | 2174-2241 |
| Built-in services | `OpenCmsCore.java` | 2141-2164 |
| Workplace UI | `CmsUIServlet.java` | 317-394 |
| Error handling | `OpenCmsServletErrorHandler.java` | 58-134 |
| Post-upgrade init | `OpenCmsCore.java` | 2724-2811 |
| Configuration init | `OpenCmsCore.java` | 1432-1912 |
| Authentication | `OpenCmsCore.java` | 1248-1335 |
| Servlet mappings | `web.xml` | 286-329 |
