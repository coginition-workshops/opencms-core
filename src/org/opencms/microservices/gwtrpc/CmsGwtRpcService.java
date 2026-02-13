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
import org.opencms.main.OpenCms;
import org.opencms.microservices.shared.auth.CmsAuthenticationService;
import org.opencms.microservices.shared.registry.CmsServiceRegistry;
import org.opencms.microservices.shared.registry.CmsServiceRegistry.ServiceHealth;
import org.opencms.security.CmsRoleViolationException;
import org.opencms.util.CmsUUID;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

import javax.servlet.ServletConfig;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * GWT RPC microservice extracted from OpenCmsCore.invokeGwtService().
 *
 * <p>This service handles all GWT RPC requests that were previously processed by
 * {@code OpenCmsCore.invokeGwtService()} (lines 2174-2241).
 *
 * <p>Original request routing in OpenCmsServlet.doGet() (lines 356-360):
 * <pre>
 *   } else if (path.endsWith(HANDLE_GWT)) {
 *       String serviceName = CmsResource.getName(path);
 *       serviceName = serviceName.substring(0, serviceName.length() - HANDLE_GWT.length());
 *       OpenCmsCore.getInstance().invokeGwtService(serviceName, req, res, getServletConfig());
 *   }
 * </pre>
 *
 * <p>Extracted functionality from invokeGwtService() (OpenCmsCore.java lines 2174-2241):
 * <ul>
 *   <li>CmsObject initialization: {@code cms = initCmsObject(req, res)}</li>
 *   <li>GWT service instantiation: {@code getGwtService(serviceName, servletConfig)}</li>
 *   <li>Permission checking: {@code rpcService.checkPermissions(cms)}</li>
 *   <li>RPC context header parsing: {@code req.getHeader("X-OcmsRpcContext")}</li>
 *   <li>Page ID resolution from RPC context</li>
 *   <li>Request URI update for container page editor context</li>
 *   <li>Service execution: {@code rpcService.service(req, res)}</li>
 *   <li>Session info update: {@code m_sessionManager.updateSessionInfo(cms, req, isBroadcastCall)}</li>
 * </ul>
 *
 * <p>Key header: X-OcmsRpcContext contains a JSON object with PAGE_ID that
 * identifies the container page being edited. This is used to set the correct
 * URI context for all RPC calls from the container page editor.
 *
 * @since 18.0
 */
public class CmsGwtRpcService {

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsGwtRpcService.class);

    /** Singleton instance. */
    private static CmsGwtRpcService INSTANCE;

    /** The authentication service. */
    private final CmsAuthenticationService m_authService;

    /** GWT service contexts cache (replaces OpenCmsCore.m_gwtServiceContexts). */
    private final ConcurrentHashMap<String, CmsGwtServiceContext> m_gwtServiceContexts;

    /** Whether this service is initialized. */
    private boolean m_initialized;

    /**
     * Private constructor.
     */
    private CmsGwtRpcService() {

        m_authService = CmsAuthenticationService.getInstance();
        m_gwtServiceContexts = new ConcurrentHashMap<>();
        m_initialized = false;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the GWT RPC service instance
     */
    public static synchronized CmsGwtRpcService getInstance() {

        if (INSTANCE == null) {
            INSTANCE = new CmsGwtRpcService();
        }
        return INSTANCE;
    }

    /**
     * Initializes the GWT RPC service.
     */
    public void initialize() {

        CmsServiceRegistry registry = CmsServiceRegistry.getInstance();
        CmsServiceRegistry.CmsServiceInfo info = registry.register(
            CmsServiceRegistry.SERVICE_GWT_RPC,
            "/opencms/*.gwt");
        info.addDependency(CmsServiceRegistry.SERVICE_AUTH);
        info.setHealth(ServiceHealth.HEALTHY);
        m_initialized = true;
        LOG.info("GWT RPC Service initialized");
    }

    /**
     * Handles a GWT RPC request.
     *
     * <p>This is the microservice equivalent of OpenCmsCore.invokeGwtService().
     *
     * <p>Original flow (OpenCmsCore.java lines 2174-2241):
     * <ol>
     *   <li>Initialize CmsObject: {@code cms = initCmsObject(req, res)}</li>
     *   <li>Get GWT service: {@code getGwtService(serviceName, servletConfig)}</li>
     *   <li>Check permissions: {@code rpcService.checkPermissions(cms)}</li>
     *   <li>Parse RPC context from X-OcmsRpcContext header</li>
     *   <li>Resolve page ID to CmsResource</li>
     *   <li>Set request URI to page's site path</li>
     *   <li>Set ADE context path attribute</li>
     *   <li>Set CmsObject on RPC service</li>
     *   <li>Call rpcService.service(req, res)</li>
     *   <li>Update session info</li>
     * </ol>
     *
     * @param serviceName the GWT RPC service name (extracted from URL path)
     * @param req the HTTP servlet request
     * @param res the HTTP servlet response
     * @param servletConfig the servlet configuration
     */
    public void handleRequest(
        String serviceName,
        HttpServletRequest req,
        HttpServletResponse res,
        ServletConfig servletConfig) {

        CmsObject cms = null;
        try {
            cms = m_authService.authenticateRequest(req, res);

            CmsGwtService rpcService = resolveGwtService(serviceName, servletConfig);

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
            rpcService.service(req, res);
            OpenCms.getSessionManager().updateSessionInfo(cms, req, rpcService.isBroadcastCall());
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
     * Resolves a GWT RPC service instance by class name.
     *
     * <p>Replaces the private {@code OpenCmsCore.getGwtService()} method (lines 2957-2968).
     * Original implementation:
     * <pre>
     *   CmsGwtServiceContext context = m_gwtServiceContexts.get(serviceName);
     *   if (context == null) {
     *       context = new CmsGwtServiceContext(serviceName);
     *       m_gwtServiceContexts.put(serviceName, context);
     *   }
     *   CmsGwtService gwtService = (CmsGwtService)Class.forName(serviceName).newInstance();
     *   gwtService.init(servletConfig);
     *   gwtService.setContext(context);
     *   return gwtService;
     * </pre>
     *
     * @param serviceName the fully qualified GWT service class name
     * @param servletConfig the servlet configuration
     * @return the GWT service instance
     * @throws Throwable if the service cannot be resolved
     */
    @SuppressWarnings("deprecation")
    private synchronized CmsGwtService resolveGwtService(String serviceName, ServletConfig servletConfig)
    throws Throwable {

        CmsGwtServiceContext context = m_gwtServiceContexts.get(serviceName);
        if (context == null) {
            context = new CmsGwtServiceContext(serviceName);
            m_gwtServiceContexts.put(serviceName, context);
        }
        CmsGwtService gwtService = (CmsGwtService)Class.forName(serviceName).newInstance();
        gwtService.init(servletConfig);
        gwtService.setContext(context);
        return gwtService;
    }

    /**
     * Returns whether this service is initialized.
     *
     * @return true if initialized
     */
    public boolean isInitialized() {

        return m_initialized;
    }
}
