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

package org.opencms.microservices.gwtrpc;

import org.opencms.file.CmsObject;
import org.opencms.file.CmsRequestContext;
import org.opencms.file.CmsResource;
import org.opencms.file.CmsResourceFilter;
import org.opencms.gwt.CmsGwtService;
import org.opencms.gwt.CmsGwtServiceContext;
import org.opencms.gwt.shared.CmsGwtConstants;
import org.opencms.json.JSONObject;
import org.opencms.main.CmsLog;
import org.opencms.main.CmsSessionManager;
import org.opencms.main.OpenCms;
import org.opencms.microservices.auth.CmsAuthenticationService;
import org.opencms.microservices.common.CmsServiceResponse;
import org.opencms.security.CmsRoleViolationException;
import org.opencms.util.CmsUUID;

import java.io.IOException;

import javax.servlet.ServletConfig;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * GWT RPC microservice that extracts GWT service invocation logic from the monolithic servlet.
 *
 * <p>This service migrates the complete {@code OpenCmsCore.invokeGwtService()} method
 * (lines 2174-2241) including:
 * <ul>
 *   <li>CmsObject initialization via authentication service</li>
 *   <li>GWT RPC service instantiation and permission checking</li>
 *   <li>RPC context parsing from {@code X-OcmsRpcContext} header</li>
 *   <li>Page ID resolution for container page editor context</li>
 *   <li>Service execution with session updates</li>
 *   <li>Permission violation handling (HTTP 401)</li>
 *   <li>General error handling (HTTP 500)</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsGwtRpcService {

    private static final Log LOG = CmsLog.getLog(CmsGwtRpcService.class);

    private final CmsAuthenticationService m_authService;
    private final CmsSessionManager m_sessionManager;
    private final java.util.function.BiFunction<String, ServletConfig, CmsGwtService> m_serviceFactory;

    /**
     * Creates a new GWT RPC service with the given dependencies.
     *
     * <p>The {@code serviceFactory} replaces the direct call to
     * {@code OpenCmsCore.getInstance().getGwtService()} which is a private method.
     * In the microservices architecture, the factory function is injected to
     * decouple from the singleton.</p>
     *
     * @param authService the authentication service for CmsObject initialization
     * @param sessionManager the session manager for session updates
     * @param serviceFactory factory function for GWT RPC service instantiation
     */
    public CmsGwtRpcService(
        CmsAuthenticationService authService,
        CmsSessionManager sessionManager,
        java.util.function.BiFunction<String, ServletConfig, CmsGwtService> serviceFactory) {

        m_authService = authService;
        m_sessionManager = sessionManager;
        m_serviceFactory = serviceFactory;
    }

    /**
     * Invokes a GWT RPC service by name.
     *
     * <p>This is a direct migration of {@code OpenCmsCore.invokeGwtService()} (lines 2174-2241).
     * The complete invocation flow is preserved:
     * <ol>
     *   <li>Initialize CmsObject from request via {@code m_authService.initCmsObject()}</li>
     *   <li>Instantiate the GWT RPC service class</li>
     *   <li>Check permissions via {@code rpcService.checkPermissions(cms)}</li>
     *   <li>Parse RPC context from {@code X-OcmsRpcContext} header</li>
     *   <li>Resolve page ID if present in RPC context</li>
     *   <li>Set URI in request context to container page path</li>
     *   <li>Set ADE context path attribute</li>
     *   <li>Execute the RPC service</li>
     *   <li>Update session info with broadcast call flag</li>
     * </ol>
     *
     * <p>Error handling matches the original:
     * <ul>
     *   <li>{@code CmsRoleViolationException} → HTTP 401 (logged at DEBUG level)</li>
     *   <li>All other {@code Throwable} → HTTP 500 (logged at ERROR level)</li>
     * </ul></p>
     *
     * @param serviceName the GWT RPC service class name (without {@code .gwt} suffix)
     * @param req the current HTTP servlet request
     * @param res the current HTTP servlet response
     * @param servletConfig the servlet configuration for service instantiation
     */
    public void invokeGwtService(
        String serviceName,
        HttpServletRequest req,
        HttpServletResponse res,
        ServletConfig servletConfig) {

        CmsObject cms = null;
        try {
            cms = m_authService.initCmsObject(req, res);
            CmsGwtService rpcService = m_serviceFactory.apply(serviceName, servletConfig);
            rpcService.checkPermissions(cms);
            String rpcContextStr = req.getHeader("X-OcmsRpcContext");
            if (rpcContextStr == null) {
                rpcContextStr = "{}";
            }
            JSONObject rpcContext = new JSONObject(rpcContextStr);
            String pageIdStr = rpcContext.optString(CmsGwtConstants.RpcContext.PAGE_ID);
            CmsResource page = null;
            if (CmsUUID.isValidUUID(pageIdStr)) {
                try {
                    page = cms.readResource(new CmsUUID(pageIdStr), CmsResourceFilter.IGNORE_EXPIRATION);
                } catch (Exception e) {
                    LOG.error("Page id " + pageIdStr + " is unreadable: " + e.getLocalizedMessage(), e);
                }
            }
            if (page != null) {
                cms.getRequestContext().setUri(cms.getSitePath(page));
                cms.getRequestContext().setAttribute(CmsRequestContext.ATTRIBUTE_ADE_CONTEXT_PATH, page.getRootPath());
            }

            rpcService.setCms(cms);
            Object lock = req.getSession();
            if (lock == null) {
                lock = new Object();
            }
            rpcService.service(req, res);
            m_sessionManager.updateSessionInfo(cms, req, rpcService.isBroadcastCall());
        } catch (CmsRoleViolationException rv) {
            LOG.debug(rv.getLocalizedMessage(), rv);
            int status = HttpServletResponse.SC_UNAUTHORIZED;
            res.setStatus(status);
            try {
                res.sendError(status, rv.toString());
            } catch (IOException e) {
                LOG.error(e.getLocalizedMessage(), e);
            }
        } catch (Throwable t) {
            LOG.error(t.getLocalizedMessage(), t);
            int status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
            res.setStatus(status);
            try {
                res.sendError(status, t.toString());
            } catch (IOException e) {
                LOG.error(e.getLocalizedMessage(), e);
            }
        }
    }

    /**
     * Parses the RPC context from the request header.
     *
     * <p>Extracts and parses the {@code X-OcmsRpcContext} header that is sent by the
     * GWT client with each RPC call. This header contains JSON with context information
     * including the current page ID for the container page editor.</p>
     *
     * @param req the current HTTP request
     * @return the parsed RPC context as a JSON object
     */
    public JSONObject parseRpcContext(HttpServletRequest req) {

        String rpcContextStr = req.getHeader("X-OcmsRpcContext");
        if (rpcContextStr == null) {
            rpcContextStr = "{}";
        }
        try {
            return new JSONObject(rpcContextStr);
        } catch (Exception e) {
            LOG.warn("Failed to parse RPC context header: " + rpcContextStr, e);
            return new JSONObject();
        }
    }

    /**
     * Resolves the page resource from the RPC context.
     *
     * <p>Mirrors the page ID resolution in {@code OpenCmsCore.invokeGwtService()} at lines
     * 2194-2206. If the RPC context contains a valid page ID, the corresponding resource
     * is read and the CmsObject's URI and ADE context path are updated.</p>
     *
     * @param cms the current CmsObject
     * @param rpcContext the parsed RPC context
     * @return the resolved page resource, or {@code null} if not found
     */
    public CmsResource resolvePageFromContext(CmsObject cms, JSONObject rpcContext) {

        String pageIdStr = rpcContext.optString(CmsGwtConstants.RpcContext.PAGE_ID);
        if (CmsUUID.isValidUUID(pageIdStr)) {
            try {
                CmsResource page = cms.readResource(new CmsUUID(pageIdStr), CmsResourceFilter.IGNORE_EXPIRATION);
                if (page != null) {
                    cms.getRequestContext().setUri(cms.getSitePath(page));
                    cms.getRequestContext().setAttribute(
                        CmsRequestContext.ATTRIBUTE_ADE_CONTEXT_PATH,
                        page.getRootPath());
                }
                return page;
            } catch (Exception e) {
                LOG.error("Page id " + pageIdStr + " is unreadable: " + e.getLocalizedMessage(), e);
            }
        }
        return null;
    }
}
