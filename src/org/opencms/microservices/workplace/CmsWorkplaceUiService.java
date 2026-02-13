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

package org.opencms.microservices.workplace;

import org.opencms.file.CmsObject;
import org.opencms.main.CmsLog;
import org.opencms.main.OpenCms;
import org.opencms.microservices.shared.auth.CmsAuthenticationService;
import org.opencms.microservices.shared.config.CmsConfigurationService;
import org.opencms.microservices.shared.registry.CmsServiceRegistry;
import org.opencms.microservices.shared.registry.CmsServiceRegistry.ServiceHealth;
import org.opencms.security.CmsRoleViolationException;
import org.opencms.util.CmsRequestUtil;

import java.io.IOException;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * Workplace UI microservice extracted from CmsUIServlet.
 *
 * <p>This service handles all workplace UI requests that were previously processed by
 * {@code CmsUIServlet.service()} (lines 317-356).
 *
 * <p>Original servlet mappings from web.xml (lines 286-324):
 * <ul>
 *   <li>{@code /workplace/*} - Main workplace UI (CmsUIServlet)</li>
 *   <li>{@code /workplace/sitemap/*} - Sitemap UI (CmsSitemapServlet)</li>
 *   <li>{@code /workplace/dialogs/*} - Dialog UI (CmsDialogServlet)</li>
 *   <li>{@code /workplace/errorpage/*} - Error page UI (CmsErrorServlet)</li>
 *   <li>{@code /VAADIN/*} - Vaadin static resources</li>
 * </ul>
 *
 * <p>Extracted functionality from CmsUIServlet.service() (lines 317-394):
 * <ul>
 *   <li>Cross-site frame embedding prevention</li>
 *   <li>VAADIN static resource pass-through</li>
 *   <li>Runlevel checking (same as OpenCmsServlet)</li>
 *   <li>Server version header</li>
 *   <li>Workplace site validation: only serve if request matches workplace site</li>
 *   <li>CMS context initialization: {@code OpenCmsCore.initCmsContextForUI(req, res, servlet)}</li>
 *   <li>Vaadin service delegation: {@code super.service(req, res)}</li>
 *   <li>Session info update with heartbeat detection</li>
 * </ul>
 *
 * <p>Key security check (CmsUIServlet.java line 346):
 * {@code if ((OpenCms.getSiteManager().getSites().size() > 1) && !OpenCms.getSiteManager().isWorkplaceRequest(request))}
 * This prevents accessing the workplace from non-workplace sites.
 *
 * <p>Thread-local replacement:
 * The original CmsUIServlet stored CmsObject in {@code m_perThreadCmsObject} ThreadLocal.
 * This service receives the CmsObject from the authentication service instead.
 *
 * @since 18.0
 */
public class CmsWorkplaceUiService {

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsWorkplaceUiService.class);

    /** Singleton instance. */
    private static CmsWorkplaceUiService INSTANCE;

    /** The authentication service. */
    private final CmsAuthenticationService m_authService;

    /** The configuration service. */
    private final CmsConfigurationService m_configService;

    /** Whether this service is initialized. */
    private boolean m_initialized;

    /** Request attribute key for storing the authenticated CmsObject. */
    public static final String ATTR_CMS_OBJECT = "org.opencms.microservices.workplace.CmsObject";

    /** The Vaadin servlet path for RequestDispatcher forwarding. */
    private static final String VAADIN_SERVLET_PATH = "/workplace";

    /**
     * Private constructor.
     */
    private CmsWorkplaceUiService() {

        m_authService = CmsAuthenticationService.getInstance();
        m_configService = CmsConfigurationService.getInstance();
        m_initialized = false;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the workplace UI service instance
     */
    public static synchronized CmsWorkplaceUiService getInstance() {

        if (INSTANCE == null) {
            INSTANCE = new CmsWorkplaceUiService();
        }
        return INSTANCE;
    }

    /**
     * Initializes the workplace UI service.
     */
    public void initialize() {

        CmsServiceRegistry registry = CmsServiceRegistry.getInstance();
        CmsServiceRegistry.CmsServiceInfo info = registry.register(
            CmsServiceRegistry.SERVICE_WORKPLACE,
            "/workplace/*");
        info.addDependency(CmsServiceRegistry.SERVICE_AUTH);
        info.addDependency(CmsServiceRegistry.SERVICE_CONFIG);
        info.setHealth(ServiceHealth.HEALTHY);
        m_initialized = true;
        LOG.info("Workplace UI Service initialized");
    }

    /**
     * Validates that the request is targeting the workplace site.
     *
     * <p>Extracted from CmsUIServlet.service() (line 346):
     * <pre>
     * if ((OpenCms.getSiteManager().getSites().size() > 1)
     *     && !OpenCms.getSiteManager().isWorkplaceRequest(request)) {
     *     response.sendError(HttpServletResponse.SC_NOT_FOUND);
     *     return;
     * }
     * </pre>
     *
     * <p>This security check ensures the workplace is only accessible from the
     * configured workplace site, preventing access from content delivery sites.
     *
     * @param req the HTTP request
     * @return true if the request is a valid workplace request
     */
    public boolean isValidWorkplaceRequest(HttpServletRequest req) {

        return (OpenCms.getSiteManager().getSites().size() <= 1)
            || OpenCms.getSiteManager().isWorkplaceRequest(req);
    }

    /**
     * Handles a workplace UI request.
     *
     * <p>This is the microservice equivalent of CmsUIServlet.service() (lines 317-394).
     *
     * <p>Original flow:
     * <ol>
     *   <li>Disable cross-site frame embedding</li>
     *   <li>Check if VAADIN resource request (pass through)</li>
     *   <li>Check runlevel</li>
     *   <li>Set server version header</li>
     *   <li>Validate workplace site</li>
     *   <li>Initialize CMS context for UI</li>
     *   <li>Delegate to Vaadin service</li>
     *   <li>Update session info</li>
     * </ol>
     *
     * <p>Since this is a modular monolith (same JVM), after authentication and session update,
     * the CmsObject is stored as a request attribute and the request is forwarded to the
     * original CmsUIServlet via {@link RequestDispatcher#forward}. This preserves the Vaadin
     * lifecycle while allowing the microservice to handle cross-cutting concerns.
     *
     * @param req the HTTP servlet request
     * @param res the HTTP servlet response
     * @return the authenticated CmsObject, or null if request was fully handled
     * @throws IOException if an I/O error occurs
     */
    public CmsObject handleRequest(HttpServletRequest req, HttpServletResponse res) throws IOException {

        CmsRequestUtil.disableCrossSiteFrameEmbedding(res);

        if (req.getRequestURI().contains("/VAADIN")) {
            forwardToVaadinServlet(req, res);
            return null;
        }

        int runlevel = OpenCms.getRunLevel();

        res.setHeader(CmsRequestUtil.HEADER_SERVER, m_configService.getServerVersion());

        if (runlevel != OpenCms.RUNLEVEL_4_SERVLET_ACCESS) {
            if (runlevel == OpenCms.RUNLEVEL_3_SHELL_ACCESS) {
                LOG.info("System at shell runlevel, workplace not available yet");
            }
            res.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }

        if (!isValidWorkplaceRequest(req)) {
            res.sendError(HttpServletResponse.SC_NOT_FOUND);
            return null;
        }

        try {
            CmsObject cms = m_authService.authenticateRequest(req, res);
            OpenCms.getSessionManager().updateSessionInfo(cms, req, isHeartbeatRequest(req));
            req.setAttribute(ATTR_CMS_OBJECT, cms);
            forwardToVaadinServlet(req, res);
            return cms;
        } catch (CmsRoleViolationException rv) {
            LOG.debug(rv.getLocalizedMessage(), rv);
            int status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
            res.setStatus(status);
            try {
                res.sendError(status, rv.toString());
            } catch (IOException e) {
                LOG.error(e.getLocalizedMessage(), e);
            }
            return null;
        } catch (Throwable t) {
            LOG.error(t.getLocalizedMessage(), t);
            int status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
            res.setStatus(status);
            try {
                res.sendError(status, t.toString());
            } catch (IOException e) {
                LOG.error(e.getLocalizedMessage(), e);
            }
            return null;
        }
    }

    /**
     * Checks whether the given request is a heartbeat request.
     *
     * <p>Extracted from CmsUIServlet.isHeartbeatRequest() (lines 449-456).
     * Vaadin sends heartbeat requests to keep sessions alive.
     *
     * @param request the HTTP request
     * @return true if this is a heartbeat request
     */
    private boolean isHeartbeatRequest(HttpServletRequest request) {

        String pathInfo = request.getPathInfo();
        return (pathInfo != null) && pathInfo.startsWith("/HEARTBEAT/");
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
     * Forwards the request to the original CmsUIServlet (Vaadin) via RequestDispatcher.
     *
     * <p>The original CmsUIServlet stored the CmsObject in a ThreadLocal and called
     * {@code super.service(req, res)} to delegate to Vaadin. In the modular monolith,
     * we store the CmsObject as a request attribute (see {@link #ATTR_CMS_OBJECT})
     * and use RequestDispatcher.forward() to delegate to the Vaadin servlet registered
     * at {@code /workplace/*}.
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @throws IOException if forwarding fails
     */
    private void forwardToVaadinServlet(HttpServletRequest req, HttpServletResponse res) throws IOException {

        try {
            RequestDispatcher dispatcher = req.getServletContext().getNamedDispatcher("CmsUIServlet");
            if (dispatcher != null) {
                dispatcher.forward(req, res);
            } else {
                dispatcher = req.getRequestDispatcher(VAADIN_SERVLET_PATH + req.getPathInfo());
                if (dispatcher != null) {
                    dispatcher.forward(req, res);
                } else {
                    LOG.error("No RequestDispatcher available for Vaadin servlet forwarding");
                    if (!res.isCommitted()) {
                        res.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Vaadin servlet unavailable");
                    }
                }
            }
        } catch (ServletException e) {
            LOG.error("Error forwarding to Vaadin servlet", e);
            if (!res.isCommitted()) {
                res.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, e.getLocalizedMessage());
            }
        }
    }
}
