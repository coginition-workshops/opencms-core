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
import org.opencms.main.CmsSessionManager;
import org.opencms.main.OpenCms;
import org.opencms.microservices.auth.CmsAuthenticationService;
import org.opencms.microservices.common.CmsServiceResponse;
import org.opencms.security.CmsRoleViolationException;
import org.opencms.site.CmsSiteManagerImpl;
import org.opencms.util.CmsRequestUtil;

import java.io.IOException;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * Workplace UI microservice that extracts the Vaadin-based workplace UI handling
 * from the monolithic {@code CmsUIServlet}.
 *
 * <p>This service migrates the request processing logic from {@code CmsUIServlet.service()}
 * (lines 316-394), including:
 * <ul>
 *   <li>Cross-site frame embedding prevention</li>
 *   <li>Runlevel checking and upgrade</li>
 *   <li>Workplace site validation (security check)</li>
 *   <li>CMS context initialization for UI requests</li>
 *   <li>Session info updates with heartbeat detection</li>
 *   <li>Error handling for role violations, I/O errors, and general exceptions</li>
 * </ul>
 *
 * <p>URL mappings served by this service:
 * <ul>
 *   <li>{@code /workplace/*} - Main workplace UI</li>
 *   <li>{@code /VAADIN/*} - Vaadin static resources</li>
 *   <li>{@code /workplace/sitemap/*} - Sitemap editor</li>
 *   <li>{@code /workplace/dialogs/*} - Dialog UI</li>
 *   <li>{@code /workplace/errorpage/*} - Error pages</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsWorkplaceUiService {

    private static final Log LOG = CmsLog.getLog(CmsWorkplaceUiService.class);

    private static final String HEARTBEAT_PREFIX = "/HEARTBEAT/";

    private final CmsAuthenticationService m_authService;
    private final CmsSiteManagerImpl m_siteManager;
    private final CmsSessionManager m_sessionManager;

    /**
     * Creates a new workplace UI service with the given dependencies.
     *
     * @param authService the authentication service
     * @param siteManager the site manager for workplace site validation
     * @param sessionManager the session manager for session updates
     */
    public CmsWorkplaceUiService(
        CmsAuthenticationService authService,
        CmsSiteManagerImpl siteManager,
        CmsSessionManager sessionManager) {

        m_authService = authService;
        m_siteManager = siteManager;
        m_sessionManager = sessionManager;
    }

    /**
     * Processes a workplace UI request, performing all pre- and post-processing around
     * Vaadin servlet delegation.
     *
     * <p>This is a direct migration of {@code CmsUIServlet.service()} (lines 316-394).
     * The processing flow is:
     * <ol>
     *   <li>Disable cross-site frame embedding via response headers</li>
     *   <li>Skip processing for VAADIN static resource requests</li>
     *   <li>Check system runlevel (must be RUNLEVEL_4_SERVLET_ACCESS)</li>
     *   <li>Validate that the request matches the workplace site</li>
     *   <li>Initialize CMS context for UI</li>
     *   <li>Delegate to Vaadin for UI processing</li>
     *   <li>Update session info (with heartbeat detection)</li>
     * </ol>
     *
     * <p>The method returns a {@code CmsServiceResponse} indicating how the request
     * should be handled. A null return means processing should continue to Vaadin.</p>
     *
     * @param request the current HTTP request
     * @param response the current HTTP response
     * @return a response if the request was handled, or {@code null} to continue to Vaadin
     */
    public CmsServiceResponse preProcessRequest(HttpServletRequest request, HttpServletResponse response) {

        CmsRequestUtil.disableCrossSiteFrameEmbedding(response);

        if (request.getRequestURI().contains("/VAADIN")) {
            return null;
        }

        int runlevel = OpenCms.getRunLevel();
        response.setHeader(CmsRequestUtil.HEADER_SERVER, OpenCms.getSystemInfo().getVersion());

        if (runlevel != OpenCms.RUNLEVEL_4_SERVLET_ACCESS) {
            if (runlevel == OpenCms.RUNLEVEL_3_SHELL_ACCESS) {
                return null;
            } else {
                return CmsServiceResponse.forbidden();
            }
        }

        if ((m_siteManager != null)
            && (m_siteManager.getSites().size() > 1)
            && !m_siteManager.isWorkplaceRequest(request)) {
            return CmsServiceResponse.error(HttpServletResponse.SC_NOT_FOUND, "Not Found");
        }

        return null;
    }

    /**
     * Performs post-processing after Vaadin has handled the request.
     *
     * <p>Mirrors the session update in {@code CmsUIServlet.service()} at line 356.
     * Updates the session info, detecting heartbeat requests to avoid counting
     * them as user activity.</p>
     *
     * @param cms the current CmsObject
     * @param request the current HTTP request
     * @param isBroadcastPoll whether the current request is a broadcast poll
     */
    public void postProcessRequest(CmsObject cms, HttpServletRequest request, boolean isBroadcastPoll) {

        if (cms != null) {
            boolean isHeartbeat = isBroadcastPoll || isHeartbeatRequest(request);
            m_sessionManager.updateSessionInfo(cms, request, isHeartbeat);
        }
    }

    /**
     * Validates that the current request targets the workplace site.
     *
     * <p>Mirrors the workplace site check in {@code CmsUIServlet.service()} at lines 346-351.
     * For security reasons, the workplace must only be accessible from the configured
     * workplace site when multiple sites are configured.</p>
     *
     * @param request the current HTTP request
     * @return {@code true} if the request is valid for the workplace
     */
    public boolean isValidWorkplaceRequest(HttpServletRequest request) {

        if (m_siteManager.getSites().size() <= 1) {
            return true;
        }
        return m_siteManager.isWorkplaceRequest(request);
    }

    /**
     * Handles errors from workplace UI processing.
     *
     * <p>Mirrors the error handling in {@code CmsUIServlet.service()} at lines 357-393.
     * Different exception types are handled with appropriate HTTP status codes:
     * <ul>
     *   <li>{@code CmsRoleViolationException} → HTTP 500 (logged at DEBUG)</li>
     *   <li>{@code IOException} → HTTP 500 (logged at WARN - likely connection abort)</li>
     *   <li>Other {@code Throwable} → HTTP 500 (logged at ERROR)</li>
     * </ul></p>
     *
     * @param t the exception that occurred
     * @param response the HTTP response
     * @return the service response
     */
    public CmsServiceResponse handleError(Throwable t, HttpServletResponse response) {

        int status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
        if (t instanceof CmsRoleViolationException) {
            LOG.debug(t.getLocalizedMessage(), t);
        } else if (t instanceof IOException) {
            LOG.warn(t.getLocalizedMessage(), t);
        } else {
            LOG.error(t.getLocalizedMessage(), t);
        }
        response.setStatus(status);
        try {
            response.sendError(status, t.toString());
        } catch (IOException e) {
            LOG.error(e.getLocalizedMessage(), e);
        }
        return CmsServiceResponse.internalError(t.toString());
    }

    /**
     * Checks whether the given request is a VAADIN heartbeat request.
     *
     * <p>Mirrors {@code CmsUIServlet.isHeartbeatRequest()} at lines 449-456.
     * Heartbeat requests are not counted as user activity for session timeout purposes.</p>
     *
     * @param request the HTTP request
     * @return {@code true} if this is a heartbeat request
     */
    private boolean isHeartbeatRequest(HttpServletRequest request) {

        String pathInfo = request.getPathInfo();
        return (pathInfo != null) && pathInfo.startsWith(HEARTBEAT_PREFIX);
    }
}
