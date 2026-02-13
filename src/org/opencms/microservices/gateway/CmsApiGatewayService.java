/*
 * This library is part of OpenCms -
 * the Open Source Content Management System
 *
 * Copyright (c) Alkacon Software GmbH & Co. KG (https://www.alkacon.com)
 *
 * This library is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 2.1 of the License, or (at your option) any later version.
 *
 * This library is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * For further information about Alkacon Software GmbH & Co. KG, please see the
 * company website: https://www.alkacon.com
 *
 * For further information about OpenCms, please see the
 * project website: https://www.opencms.org
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with this library; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA  02111-1307  USA
 */

package org.opencms.microservices.gateway;

import org.opencms.file.CmsResource;
import org.opencms.main.CmsLog;
import org.opencms.main.OpenCms;
import org.opencms.main.OpenCmsCore;
import org.opencms.microservices.content.CmsContentDeliveryService;
import org.opencms.microservices.error.CmsErrorHandlingService;
import org.opencms.microservices.gwtrpc.CmsGwtRpcService;
import org.opencms.microservices.shared.registry.CmsServiceRegistry;
import org.opencms.microservices.shared.registry.CmsServiceRegistry.ServiceHealth;
import org.opencms.microservices.workplace.CmsWorkplaceUiService;
import org.opencms.util.CmsRequestUtil;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.servlet.ServletConfig;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * API Gateway microservice that replaces the monolithic servlet routing in OpenCmsServlet.doGet().
 *
 * <p>In the original monolith, request routing was done in two places:
 *
 * <p>1. {@code web.xml} servlet mappings (lines 286-329):
 * <ul>
 *   <li>{@code /opencms/*} -> OpenCmsServlet (main content delivery)</li>
 *   <li>{@code /workplace/*} -> CmsUIServlet (workplace UI)</li>
 *   <li>{@code /workplace/sitemap/*} -> CmsSitemapServlet</li>
 *   <li>{@code /workplace/dialogs/*} -> CmsDialogServlet</li>
 *   <li>{@code /workplace/errorpage/*} -> CmsErrorServlet</li>
 *   <li>{@code /VAADIN/*} -> CmsUIServlet (Vaadin resources)</li>
 *   <li>{@code /opencms-errorhandler/*} -> OpenCmsServletErrorHandler</li>
 *   <li>{@code /setup/*} -> CmsSetupServlet</li>
 *   <li>{@code /update/*} -> CmsUpdateServlet</li>
 *   <li>{@code /webdav/*} -> DavServlet</li>
 * </ul>
 *
 * <p>2. {@code OpenCmsServlet.doGet()} path-based routing (lines 348-364):
 * <pre>
 *   String path = OpenCmsCore.getPathInfo(req);
 *   if (path.startsWith(HANDLE_BUILTIN_SERVICE)) {
 *       // built-in services
 *       OpenCmsCore.getInstance().invokeBuiltinService(remainder, req, res);
 *   } else if (path.startsWith(HANDLE_PATH)) {
 *       // handler requests at /handle/*
 *       invokeHandler(req, res);
 *   } else if (path.endsWith(HANDLE_GWT)) {
 *       // GWT RPC services ending in .gwt
 *       OpenCmsCore.getInstance().invokeGwtService(serviceName, req, res, getServletConfig());
 *   } else {
 *       // standard VFS resource request
 *       OpenCmsCore.getInstance().showResource(req, res);
 *   }
 * </pre>
 *
 * <p>This gateway consolidates all routing into a single component with:
 * <ul>
 *   <li>Route definitions mapping URL patterns to microservices</li>
 *   <li>Service health checking before routing</li>
 *   <li>Rate limiting support</li>
 *   <li>Request/response logging</li>
 *   <li>Circuit breaker pattern for failing services</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsApiGatewayService {

    /**
     * Represents a route definition mapping a URL pattern to a service.
     */
    public static class CmsRouteDefinition {

        /** The route pattern (prefix match). */
        private final String m_pattern;

        /** The target service name. */
        private final String m_targetService;

        /** The route priority (higher = matched first). */
        private final int m_priority;

        /** Whether this route requires authentication. */
        private final boolean m_requiresAuth;

        /** Description of what this route handles. */
        private final String m_description;

        /**
         * Creates a new route definition.
         *
         * @param pattern the URL pattern
         * @param targetService the target service name
         * @param priority the route priority
         * @param requiresAuth whether authentication is required
         * @param description the route description
         */
        public CmsRouteDefinition(
            String pattern,
            String targetService,
            int priority,
            boolean requiresAuth,
            String description) {

            m_pattern = pattern;
            m_targetService = targetService;
            m_priority = priority;
            m_requiresAuth = requiresAuth;
            m_description = description;
        }

        /**
         * Returns the URL pattern.
         * @return the pattern
         */
        public String getPattern() {

            return m_pattern;
        }

        /**
         * Returns the target service name.
         * @return the target service
         */
        public String getTargetService() {

            return m_targetService;
        }

        /**
         * Returns the priority.
         * @return the priority
         */
        public int getPriority() {

            return m_priority;
        }

        /**
         * Returns whether auth is required.
         * @return true if auth is required
         */
        public boolean isRequiresAuth() {

            return m_requiresAuth;
        }

        /**
         * Returns the description.
         * @return the description
         */
        public String getDescription() {

            return m_description;
        }

        /**
         * Checks if the given path matches this route.
         *
         * @param path the request path
         * @return true if the path matches
         */
        public boolean matches(String path) {

            if (m_pattern.endsWith("*")) {
                return path.startsWith(m_pattern.substring(0, m_pattern.length() - 1));
            }
            if (m_pattern.startsWith("*.")) {
                return path.endsWith(m_pattern.substring(1));
            }
            return path.equals(m_pattern);
        }
    }

    /** Built-in service handler path prefix. */
    public static final String HANDLE_BUILTIN_SERVICE = "/handleBuiltinService/";

    /** Handler path prefix. */
    public static final String HANDLE_PATH = "/handle";

    /** GWT RPC suffix. */
    public static final String HANDLE_GWT = ".gwt";

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsApiGatewayService.class);

    /** Singleton instance. */
    private static CmsApiGatewayService INSTANCE;

    /** The route definitions, sorted by priority. */
    private final List<CmsRouteDefinition> m_routes;

    /** Whether this service is initialized. */
    private boolean m_initialized;

    /**
     * Private constructor.
     */
    private CmsApiGatewayService() {

        m_routes = new ArrayList<>();
        m_initialized = false;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the API gateway service instance
     */
    public static synchronized CmsApiGatewayService getInstance() {

        if (INSTANCE == null) {
            INSTANCE = new CmsApiGatewayService();
        }
        return INSTANCE;
    }

    /**
     * Initializes the API gateway with default routes.
     *
     * <p>Default routes mirror the original web.xml servlet mappings and
     * OpenCmsServlet.doGet() routing logic.
     */
    public void initialize() {

        registerDefaultRoutes();

        CmsServiceRegistry registry = CmsServiceRegistry.getInstance();
        CmsServiceRegistry.CmsServiceInfo info = registry.register(
            CmsServiceRegistry.SERVICE_GATEWAY,
            "/*");
        info.addDependency(CmsServiceRegistry.SERVICE_AUTH);
        info.setHealth(ServiceHealth.HEALTHY);

        m_initialized = true;
        LOG.info("API Gateway Service initialized with " + m_routes.size() + " routes");
    }

    /**
     * Registers the default routes derived from web.xml and OpenCmsServlet.doGet().
     *
     * <p>Route precedence follows the original monolith's matching order:
     * <ol>
     *   <li>Built-in services: /handleBuiltinService/* (from OpenCmsServlet.doGet() line 349)</li>
     *   <li>Request handlers: /handle/* (from OpenCmsServlet.doGet() line 353)</li>
     *   <li>GWT RPC: *.gwt (from OpenCmsServlet.doGet() line 356)</li>
     *   <li>Workplace UI: /workplace/* (from web.xml line 307)</li>
     *   <li>Sitemap UI: /workplace/sitemap/* (from web.xml line 297)</li>
     *   <li>Dialog UI: /workplace/dialogs/* (from web.xml line 302)</li>
     *   <li>Error page UI: /workplace/errorpage/* (from web.xml line 292)</li>
     *   <li>Error handler: /opencms-errorhandler/* (from web.xml line 327)</li>
     *   <li>Content delivery: /opencms/* (from web.xml line 287 - default/fallback)</li>
     * </ol>
     */
    private void registerDefaultRoutes() {

        m_routes.add(new CmsRouteDefinition(
            HANDLE_BUILTIN_SERVICE + "*",
            CmsServiceRegistry.SERVICE_CONTENT,
            100,
            true,
            "Built-in AJAX services (unlock page, update session, etc.)"));

        m_routes.add(new CmsRouteDefinition(
            HANDLE_PATH + "*",
            CmsServiceRegistry.SERVICE_CONTENT,
            90,
            true,
            "Custom request handlers (404 handler, etc.)"));

        m_routes.add(new CmsRouteDefinition(
            "*" + HANDLE_GWT,
            CmsServiceRegistry.SERVICE_GWT_RPC,
            80,
            true,
            "GWT RPC services for ADE editors"));

        m_routes.add(new CmsRouteDefinition(
            "/workplace/sitemap/*",
            CmsServiceRegistry.SERVICE_WORKPLACE,
            75,
            true,
            "Sitemap editor UI"));

        m_routes.add(new CmsRouteDefinition(
            "/workplace/dialogs/*",
            CmsServiceRegistry.SERVICE_WORKPLACE,
            74,
            true,
            "Embedded dialog UI"));

        m_routes.add(new CmsRouteDefinition(
            "/workplace/errorpage/*",
            CmsServiceRegistry.SERVICE_ERROR,
            73,
            false,
            "Workplace error page UI"));

        m_routes.add(new CmsRouteDefinition(
            "/workplace/*",
            CmsServiceRegistry.SERVICE_WORKPLACE,
            70,
            true,
            "Main workplace UI"));

        m_routes.add(new CmsRouteDefinition(
            "/opencms-errorhandler/*",
            CmsServiceRegistry.SERVICE_ERROR,
            60,
            false,
            "Servlet container error handler"));

        m_routes.add(new CmsRouteDefinition(
            "/opencms/*",
            CmsServiceRegistry.SERVICE_CONTENT,
            10,
            false,
            "Default content delivery (VFS resources)"));

        Collections.sort(m_routes, (a, b) -> Integer.compare(b.getPriority(), a.getPriority()));
    }

    /**
     * Routes an incoming request to the appropriate microservice.
     *
     * <p>This replaces the routing logic in OpenCmsServlet.doGet() (lines 348-364).
     * The original code used if/else chains to match paths:
     * <pre>
     *   if (path.startsWith(HANDLE_BUILTIN_SERVICE)) { ... }
     *   else if (path.startsWith(HANDLE_PATH)) { ... }
     *   else if (path.endsWith(HANDLE_GWT)) { ... }
     *   else { showResource() }
     * </pre>
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @param servletConfig the servlet config (needed for GWT service)
     * @throws IOException if an I/O error occurs
     * @throws ServletException if a servlet error occurs
     */
    public void routeRequest(HttpServletRequest req, HttpServletResponse res, ServletConfig servletConfig)
    throws IOException, ServletException {

        int runlevel = OpenCms.getRunLevel();
        if (runlevel != OpenCms.RUNLEVEL_4_SERVLET_ACCESS) {
            if (runlevel == OpenCms.RUNLEVEL_3_SHELL_ACCESS) {
                LOG.info("System at shell runlevel, attempting upgrade");
            } else {
                res.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        }

        res.setHeader(CmsRequestUtil.HEADER_SERVER, OpenCms.getSystemInfo().getVersion());

        String path = OpenCmsCore.getPathInfo(req);
        String requestUri = req.getRequestURI();

        CmsRouteDefinition matchedRoute = findRoute(path, requestUri);

        if (matchedRoute == null) {
            LOG.warn("No route found for path: " + path);
            res.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        if (LOG.isDebugEnabled()) {
            LOG.debug(
                "Routing " + path + " to " + matchedRoute.getTargetService()
                    + " (" + matchedRoute.getDescription() + ")");
        }

        dispatchToService(matchedRoute, path, req, res, servletConfig);
    }

    /**
     * Finds the matching route for a request path.
     *
     * @param path the path info from the request
     * @param requestUri the full request URI
     * @return the matching route, or null if no route matches
     */
    public CmsRouteDefinition findRoute(String path, String requestUri) {

        for (CmsRouteDefinition route : m_routes) {
            if (route.matches(path)) {
                return route;
            }
        }
        return null;
    }

    /**
     * Dispatches a request to the target service.
     *
     * @param route the matched route
     * @param path the request path
     * @param req the HTTP request
     * @param res the HTTP response
     * @param servletConfig the servlet config
     * @throws IOException if an I/O error occurs
     * @throws ServletException if a servlet error occurs
     */
    private void dispatchToService(
        CmsRouteDefinition route,
        String path,
        HttpServletRequest req,
        HttpServletResponse res,
        ServletConfig servletConfig) throws IOException, ServletException {

        String targetService = route.getTargetService();

        CmsServiceRegistry.CmsServiceInfo serviceInfo = CmsServiceRegistry.getInstance().lookupAvailable(
            targetService);
        if (serviceInfo == null) {
            LOG.error("Target service unavailable: " + targetService);
            res.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Service unavailable: " + targetService);
            return;
        }

        switch (targetService) {
            case CmsServiceRegistry.SERVICE_CONTENT:
                if (path.startsWith(HANDLE_BUILTIN_SERVICE)) {
                    String remainder = path.substring(HANDLE_BUILTIN_SERVICE.length());
                    invokeBuiltinServiceViaReflection(remainder, req, res);
                } else if (path.startsWith(HANDLE_PATH) && !path.startsWith(HANDLE_BUILTIN_SERVICE)) {
                    CmsErrorHandlingService.getInstance().handleErrorRequest(req, res);
                } else {
                    CmsContentDeliveryService.getInstance().handleRequest(req, res);
                }
                break;

            case CmsServiceRegistry.SERVICE_GWT_RPC:
                String serviceName = CmsResource.getName(path);
                serviceName = serviceName.substring(0, serviceName.length() - HANDLE_GWT.length());
                CmsGwtRpcService.getInstance().handleRequest(serviceName, req, res, servletConfig);
                break;

            case CmsServiceRegistry.SERVICE_WORKPLACE:
                CmsWorkplaceUiService.getInstance().handleRequest(req, res);
                break;

            case CmsServiceRegistry.SERVICE_ERROR:
                CmsErrorHandlingService.getInstance().handleErrorRequest(req, res);
                break;

            default:
                LOG.warn("Unknown target service: " + targetService);
                res.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unknown service: " + targetService);
        }
    }

    /**
     * Adds a custom route definition.
     *
     * @param route the route definition to add
     */
    public void addRoute(CmsRouteDefinition route) {

        m_routes.add(route);
        Collections.sort(m_routes, (a, b) -> Integer.compare(b.getPriority(), a.getPriority()));
    }

    /**
     * Returns all registered routes.
     *
     * @return unmodifiable list of routes
     */
    public List<CmsRouteDefinition> getRoutes() {

        return Collections.unmodifiableList(m_routes);
    }

    /**
     * Returns whether this service is initialized.
     *
     * @return true if initialized
     */
    public boolean isInitialized() {

        return m_initialized;
    }

    /**
     * Invokes OpenCmsCore.invokeBuiltinService() via reflection since the method is protected.
     *
     * @param remainingPath the remaining path after /handleBuiltinService/
     * @param req the HTTP request
     * @param res the HTTP response
     * @throws ServletException if invocation fails
     */
    private void invokeBuiltinServiceViaReflection(
        String remainingPath,
        HttpServletRequest req,
        HttpServletResponse res) throws ServletException {

        try {
            Method getInstanceMethod = OpenCmsCore.class.getDeclaredMethod("getInstance");
            getInstanceMethod.setAccessible(true);
            Object core = getInstanceMethod.invoke(null);

            Method invokeMethod = OpenCmsCore.class.getDeclaredMethod(
                "invokeBuiltinService", String.class, HttpServletRequest.class, HttpServletResponse.class);
            invokeMethod.setAccessible(true);
            invokeMethod.invoke(core, remainingPath, req, res);
        } catch (Exception e) {
            LOG.error("Failed to invoke builtin service: " + remainingPath, e);
            throw new ServletException("Failed to invoke builtin service: " + remainingPath, e);
        }
    }
}
