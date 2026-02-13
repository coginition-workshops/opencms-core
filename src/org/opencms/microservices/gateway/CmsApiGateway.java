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
import org.opencms.main.OpenCmsServlet;
import org.opencms.microservices.builtin.CmsBuiltinServiceHandler;
import org.opencms.microservices.common.CmsRequestScope;
import org.opencms.microservices.common.CmsServiceResponse;
import org.opencms.microservices.content.CmsContentDeliveryService;
import org.opencms.microservices.error.CmsErrorHandlingService;
import org.opencms.microservices.gwtrpc.CmsGwtRpcService;
import org.opencms.microservices.handler.CmsRequestHandlerService;
import org.opencms.microservices.workplace.CmsWorkplaceUiService;
import org.opencms.util.CmsRequestUtil;

import javax.servlet.ServletConfig;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import java.io.IOException;

import org.apache.commons.logging.Log;

/**
 * API Gateway that routes incoming HTTP requests to the appropriate microservice.
 *
 * <p>This gateway replaces the monolithic request routing that was previously handled by:
 * <ul>
 *   <li>{@code OpenCmsServlet.doGet()} (lines 316-370) - main content/handler/GWT routing</li>
 *   <li>{@code CmsUIServlet.service()} (lines 316-394) - workplace UI routing</li>
 *   <li>{@code OpenCmsServletErrorHandler.doGet()} (lines 71-101) - error page routing</li>
 *   <li>URL pattern mappings from {@code web.xml} (lines 286-329)</li>
 * </ul>
 *
 * <p>URL routing rules (matching the original web.xml configuration):
 * <table>
 *   <tr><th>URL Pattern</th><th>Target Service</th><th>Original Servlet</th></tr>
 *   <tr><td>{@code /opencms/handleBuiltinService/*}</td><td>{@code CmsBuiltinServiceHandler}</td><td>OpenCmsServlet</td></tr>
 *   <tr><td>{@code /opencms/handle/*}</td><td>{@code CmsRequestHandlerService}</td><td>OpenCmsServlet</td></tr>
 *   <tr><td>{@code /opencms/*.gwt}</td><td>{@code CmsGwtRpcService}</td><td>OpenCmsServlet</td></tr>
 *   <tr><td>{@code /opencms/*}</td><td>{@code CmsContentDeliveryService}</td><td>OpenCmsServlet</td></tr>
 *   <tr><td>{@code /workplace/*}</td><td>{@code CmsWorkplaceUiService}</td><td>CmsUIServlet</td></tr>
 *   <tr><td>{@code /VAADIN/*}</td><td>{@code CmsWorkplaceUiService}</td><td>CmsUIServlet</td></tr>
 *   <tr><td>{@code /workplace/errorpage/*}</td><td>{@code CmsErrorHandlingService}</td><td>CmsErrorServlet</td></tr>
 *   <tr><td>{@code /workplace/sitemap/*}</td><td>{@code CmsWorkplaceUiService}</td><td>CmsSitemapServlet</td></tr>
 *   <tr><td>{@code /workplace/dialogs/*}</td><td>{@code CmsWorkplaceUiService}</td><td>CmsDialogServlet</td></tr>
 *   <tr><td>{@code /opencms-errorhandler/*}</td><td>{@code CmsErrorHandlingService}</td><td>OpenCmsServletErrorHandler</td></tr>
 * </table>
 *
 * @since 18.0
 */
public class CmsApiGateway {

    /**
     * Enumeration of target microservices that requests can be routed to.
     */
    public enum ServiceTarget {

        /** Content delivery service for VFS resources. */
        CONTENT_DELIVERY,

        /** GWT RPC service for editor operations. */
        GWT_RPC,

        /** Built-in service handler for small AJAX operations. */
        BUILTIN_SERVICE,

        /** Request handler service for configurable handlers. */
        REQUEST_HANDLER,

        /** Workplace UI service for Vaadin-based admin interface. */
        WORKPLACE_UI,

        /** Error handling service for error pages. */
        ERROR_HANDLER,

        /** Setup wizard service. */
        SETUP,

        /** Update wizard service. */
        UPDATE
    }

    private static final Log LOG = CmsLog.getLog(CmsApiGateway.class);

    private final CmsContentDeliveryService m_contentDeliveryService;
    private final CmsGwtRpcService m_gwtRpcService;
    private final CmsBuiltinServiceHandler m_builtinServiceHandler;
    private final CmsRequestHandlerService m_requestHandlerService;
    private final CmsWorkplaceUiService m_workplaceUiService;
    private final CmsErrorHandlingService m_errorHandlingService;

    /**
     * Creates a new API gateway with all required microservice dependencies.
     *
     * @param contentDeliveryService the content delivery service
     * @param gwtRpcService the GWT RPC service
     * @param builtinServiceHandler the built-in service handler
     * @param requestHandlerService the request handler service
     * @param workplaceUiService the workplace UI service
     * @param errorHandlingService the error handling service
     */
    public CmsApiGateway(
        CmsContentDeliveryService contentDeliveryService,
        CmsGwtRpcService gwtRpcService,
        CmsBuiltinServiceHandler builtinServiceHandler,
        CmsRequestHandlerService requestHandlerService,
        CmsWorkplaceUiService workplaceUiService,
        CmsErrorHandlingService errorHandlingService) {

        m_contentDeliveryService = contentDeliveryService;
        m_gwtRpcService = gwtRpcService;
        m_builtinServiceHandler = builtinServiceHandler;
        m_requestHandlerService = requestHandlerService;
        m_workplaceUiService = workplaceUiService;
        m_errorHandlingService = errorHandlingService;
    }

    /**
     * Routes an incoming request from the main OpenCms servlet path ({@code /opencms/*})
     * to the appropriate microservice.
     *
     * <p>This is a direct migration of the routing logic in {@code OpenCmsServlet.doGet()}
     * at lines 348-364. The routing order is:
     * <ol>
     *   <li>Paths starting with {@code /handleBuiltinService/} → {@code CmsBuiltinServiceHandler}</li>
     *   <li>Paths starting with {@code /handle} → {@code CmsRequestHandlerService}</li>
     *   <li>Paths ending with {@code .gwt} → {@code CmsGwtRpcService}</li>
     *   <li>All other paths → {@code CmsContentDeliveryService}</li>
     * </ol></p>
     *
     * <p>Before routing, the gateway performs the same pre-checks as the original doGet():
     * <ul>
     *   <li>Runlevel validation (lines 329-346)</li>
     *   <li>Server version header (line 332)</li>
     * </ul></p>
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @param servletConfig the servlet configuration (needed for GWT service instantiation)
     * @throws IOException if an I/O error occurs
     * @throws ServletException if a servlet error occurs
     */
    public void routeOpenCmsRequest(HttpServletRequest req, HttpServletResponse res, ServletConfig servletConfig)
    throws IOException, ServletException {

        try (CmsRequestScope requestScope = new CmsRequestScope(req)) {
            int runlevel = OpenCms.getRunLevel();
            res.setHeader(CmsRequestUtil.HEADER_SERVER, OpenCms.getSystemInfo().getVersion());

            if (runlevel != OpenCms.RUNLEVEL_4_SERVLET_ACCESS) {
                if (runlevel == OpenCms.RUNLEVEL_3_SHELL_ACCESS) {
                    return;
                } else {
                    res.sendError(HttpServletResponse.SC_FORBIDDEN);
                    return;
                }
            }

            String path = OpenCmsCore.getPathInfo(req);
            ServiceTarget target = resolveServiceTarget(path);

            switch (target) {
                case BUILTIN_SERVICE:
                    String remainder = path.substring(OpenCmsServlet.HANDLE_BUILTIN_SERVICE.length() - 1);
                    m_builtinServiceHandler.handleBuiltinService(remainder, req, res);
                    break;
                case REQUEST_HANDLER:
                    m_requestHandlerService.invokeHandler(req, res);
                    break;
                case GWT_RPC:
                    String serviceName = CmsResource.getName(path);
                    serviceName = serviceName.substring(0, serviceName.length() - OpenCmsServlet.HANDLE_GWT.length());
                    m_gwtRpcService.invokeGwtService(serviceName, req, res, servletConfig);
                    break;
                case CONTENT_DELIVERY:
                default:
                    m_contentDeliveryService.showResource(req, res, requestScope);
                    break;
            }
        }
    }

    /**
     * Routes a workplace UI request ({@code /workplace/*}, {@code /VAADIN/*}).
     *
     * <p>Delegates to the {@code CmsWorkplaceUiService} for pre-processing.
     * If pre-processing returns a response (e.g., forbidden, not found), it is
     * applied directly. Otherwise, processing continues to the Vaadin framework.</p>
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @return a response if the gateway handled it, or {@code null} to continue to Vaadin
     */
    public CmsServiceResponse routeWorkplaceRequest(HttpServletRequest req, HttpServletResponse res) {

        return m_workplaceUiService.preProcessRequest(req, res);
    }

    /**
     * Routes an error handler request ({@code /opencms-errorhandler/*}).
     *
     * <p>Delegates to the {@code CmsErrorHandlingService}. For non-default HTTP methods
     * (e.g., PROPFIND), only the original error status code is set without serving
     * an error page.</p>
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @return the service response
     * @throws IOException if an I/O error occurs
     */
    public CmsServiceResponse routeErrorRequest(HttpServletRequest req, HttpServletResponse res) throws IOException {

        if (m_errorHandlingService.isDefaultMethod(req.getMethod())) {
            return m_errorHandlingService.handleError(req, res);
        } else {
            return m_errorHandlingService.handleNonDefaultMethodError(req, res);
        }
    }

    /**
     * Resolves the target microservice for a given path within the OpenCms servlet context.
     *
     * <p>Implements the same routing logic as {@code OpenCmsServlet.doGet()} at lines 348-364:
     * <ol>
     *   <li>{@code /handleBuiltinService/*} → BUILTIN_SERVICE</li>
     *   <li>{@code /handle/*} → REQUEST_HANDLER</li>
     *   <li>{@code *.gwt} → GWT_RPC</li>
     *   <li>Everything else → CONTENT_DELIVERY</li>
     * </ol></p>
     *
     * @param path the request path (from {@code HttpServletRequest.getPathInfo()})
     * @return the target service
     */
    public ServiceTarget resolveServiceTarget(String path) {

        if (path.startsWith(OpenCmsServlet.HANDLE_BUILTIN_SERVICE)) {
            return ServiceTarget.BUILTIN_SERVICE;
        } else if (path.startsWith(OpenCmsServlet.HANDLE_PATH)) {
            return ServiceTarget.REQUEST_HANDLER;
        } else if (path.endsWith(OpenCmsServlet.HANDLE_GWT)) {
            return ServiceTarget.GWT_RPC;
        } else {
            return ServiceTarget.CONTENT_DELIVERY;
        }
    }

    /**
     * Resolves the target microservice for the full request URI, handling all servlet contexts.
     *
     * <p>Maps the URL patterns from web.xml to service targets:
     * <ul>
     *   <li>{@code /opencms/*} → delegated to {@link #resolveServiceTarget(String)}</li>
     *   <li>{@code /workplace/errorpage/*} → ERROR_HANDLER</li>
     *   <li>{@code /workplace/sitemap/*} → WORKPLACE_UI</li>
     *   <li>{@code /workplace/dialogs/*} → WORKPLACE_UI</li>
     *   <li>{@code /workplace/*} → WORKPLACE_UI</li>
     *   <li>{@code /VAADIN/*} → WORKPLACE_UI</li>
     *   <li>{@code /setup/*} → SETUP</li>
     *   <li>{@code /update/*} → UPDATE</li>
     *   <li>{@code /opencms-errorhandler/*} → ERROR_HANDLER</li>
     * </ul></p>
     *
     * @param requestUri the full request URI
     * @return the target service
     */
    public ServiceTarget resolveServiceTargetFromUri(String requestUri) {

        if (requestUri.startsWith("/opencms-errorhandler/")) {
            return ServiceTarget.ERROR_HANDLER;
        } else if (requestUri.startsWith("/workplace/errorpage/")) {
            return ServiceTarget.ERROR_HANDLER;
        } else if (requestUri.startsWith("/workplace/sitemap/")) {
            return ServiceTarget.WORKPLACE_UI;
        } else if (requestUri.startsWith("/workplace/dialogs/")) {
            return ServiceTarget.WORKPLACE_UI;
        } else if (requestUri.startsWith("/workplace/")) {
            return ServiceTarget.WORKPLACE_UI;
        } else if (requestUri.startsWith("/VAADIN/")) {
            return ServiceTarget.WORKPLACE_UI;
        } else if (requestUri.startsWith("/setup/")) {
            return ServiceTarget.SETUP;
        } else if (requestUri.startsWith("/update/")) {
            return ServiceTarget.UPDATE;
        } else if (requestUri.startsWith("/opencms/")) {
            String path = requestUri.substring("/opencms".length());
            return resolveServiceTarget(path);
        }
        return ServiceTarget.CONTENT_DELIVERY;
    }

    /**
     * Returns the content delivery service.
     *
     * @return the content delivery service
     */
    public CmsContentDeliveryService getContentDeliveryService() {

        return m_contentDeliveryService;
    }

    /**
     * Returns the GWT RPC service.
     *
     * @return the GWT RPC service
     */
    public CmsGwtRpcService getGwtRpcService() {

        return m_gwtRpcService;
    }

    /**
     * Returns the built-in service handler.
     *
     * @return the built-in service handler
     */
    public CmsBuiltinServiceHandler getBuiltinServiceHandler() {

        return m_builtinServiceHandler;
    }

    /**
     * Returns the request handler service.
     *
     * @return the request handler service
     */
    public CmsRequestHandlerService getRequestHandlerService() {

        return m_requestHandlerService;
    }

    /**
     * Returns the workplace UI service.
     *
     * @return the workplace UI service
     */
    public CmsWorkplaceUiService getWorkplaceUiService() {

        return m_workplaceUiService;
    }

    /**
     * Returns the error handling service.
     *
     * @return the error handling service
     */
    public CmsErrorHandlingService getErrorHandlingService() {

        return m_errorHandlingService;
    }
}
