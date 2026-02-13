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

package org.opencms.microservices.error;

import org.opencms.file.CmsFile;
import org.opencms.file.CmsObject;
import org.opencms.file.CmsResourceFilter;
import org.opencms.file.CmsVfsResourceNotFoundException;
import org.opencms.flex.CmsFlexController;
import org.opencms.jsp.util.CmsJspStatusBean;
import org.opencms.jsp.util.CmsJspStandardContextBean;
import org.opencms.loader.CmsJspLoader;
import org.opencms.main.CmsException;
import org.opencms.main.CmsLog;
import org.opencms.main.OpenCms;
import org.opencms.main.OpenCmsCore;
import org.opencms.microservices.shared.auth.CmsAuthenticationService;
import org.opencms.microservices.shared.registry.CmsServiceRegistry;
import org.opencms.microservices.shared.registry.CmsServiceRegistry.ServiceHealth;
import org.opencms.security.CmsSecurityException;
import org.opencms.staticexport.CmsStaticExportData;
import org.opencms.staticexport.CmsStaticExportRequest;
import org.opencms.util.CmsRequestUtil;
import org.opencms.util.CmsStringUtil;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * Error handling microservice extracted from OpenCmsServletErrorHandler and OpenCmsCore.errorHandling().
 *
 * <p>This service consolidates error handling that was split across multiple components:
 * <ul>
 *   <li>{@code OpenCmsServletErrorHandler} - servlet-level error handling (lines 58-134)</li>
 *   <li>{@code OpenCmsCore.errorHandling()} - core error handling (lines 2850+)</li>
 *   <li>{@code OpenCmsServlet.handle()} - handler-based error handling (lines 395-444)</li>
 *   <li>{@code OpenCmsServlet.openErrorHandler()} - VFS error page loading (lines 515-560)</li>
 * </ul>
 *
 * <p>Original error flow:
 * <ol>
 *   <li>web.xml maps 404 errors to /opencms-errorhandler/handle404</li>
 *   <li>web.xml maps 500 errors to /opencms-errorhandler/handle500</li>
 *   <li>OpenCmsServletErrorHandler.doGet() checks for error status attribute</li>
 *   <li>Delegates to OpenCmsServlet.handle() for 404 errors</li>
 *   <li>404 handler checks for static export data and exports if needed</li>
 *   <li>Otherwise opens error handler page from VFS /system/handler/handle/XXX.html</li>
 * </ol>
 *
 * <p>Error handling in showResource() (OpenCmsCore.java lines 2347-2351):
 * <pre>
 *   } catch (Throwable t) {
 *       errorHandling(cms, req, res, t);
 *   }
 * </pre>
 *
 * <p>The errorHandling() method (OpenCmsCore.java line 2850+):
 * <ul>
 *   <li>Removes CmsFlexController from request</li>
 *   <li>Removes CmsJspStandardContextBean from request</li>
 *   <li>Determines HTTP status code from exception type</li>
 *   <li>Handles ServletException root cause unwrapping</li>
 *   <li>Handles authorization failures vs resource not found vs server errors</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsErrorHandlingService {

    /** Path to handler error page files in the VFS. */
    private static final String HANDLE_VFS_PATH = "/system/handler/handle";

    /** Handler error page file suffix. */
    private static final String HANDLE_VFS_SUFFIX = ".html";

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsErrorHandlingService.class);

    /** Singleton instance. */
    private static CmsErrorHandlingService INSTANCE;

    /** The authentication service. */
    private final CmsAuthenticationService m_authService;

    /** Whether this service is initialized. */
    private boolean m_initialized;

    /**
     * Private constructor.
     */
    private CmsErrorHandlingService() {

        m_authService = CmsAuthenticationService.getInstance();
        m_initialized = false;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the error handling service instance
     */
    public static synchronized CmsErrorHandlingService getInstance() {

        if (INSTANCE == null) {
            INSTANCE = new CmsErrorHandlingService();
        }
        return INSTANCE;
    }

    /**
     * Initializes the error handling service.
     */
    public void initialize() {

        CmsServiceRegistry registry = CmsServiceRegistry.getInstance();
        CmsServiceRegistry.CmsServiceInfo info = registry.register(
            CmsServiceRegistry.SERVICE_ERROR,
            "/opencms-errorhandler/*");
        info.addDependency(CmsServiceRegistry.SERVICE_AUTH);
        info.setHealth(ServiceHealth.HEALTHY);
        m_initialized = true;
        LOG.info("Error Handling Service initialized");
    }

    /**
     * Handles an error request from the servlet container error page mechanism.
     *
     * <p>Extracted from OpenCmsServletErrorHandler.doGet() (lines 71-101):
     * <ol>
     *   <li>Check for javax.servlet.error.status_code request attribute</li>
     *   <li>If at servlet runlevel, delegate to full error handling</li>
     *   <li>Otherwise display a simple HTML error page</li>
     *   <li>If no error status is set, return 403 Forbidden</li>
     * </ol>
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @throws IOException if an I/O error occurs
     * @throws ServletException if a servlet error occurs
     */
    public void handleErrorRequest(HttpServletRequest req, HttpServletResponse res)
    throws IOException, ServletException {

        Integer errorStatus = (Integer)req.getAttribute(CmsJspStatusBean.ERROR_STATUS_CODE);
        if (errorStatus != null) {
            if (OpenCms.getRunLevel() > OpenCms.RUNLEVEL_3_SHELL_ACCESS) {
                handleError(req, res, errorStatus.intValue());
            } else {
                String errorMessage = (String)req.getAttribute(CmsJspStatusBean.ERROR_MESSAGE);
                if (CmsStringUtil.isEmptyOrWhitespaceOnly(errorMessage)) {
                    errorMessage = "";
                }
                String output = "<html><body>"
                    + CmsStringUtil.escapeHtml(
                        org.opencms.main.Messages.get().getBundle().key(
                            org.opencms.main.Messages.ERR_OPENCMS_NOT_INITIALIZED_2,
                            errorStatus,
                            errorMessage))
                    + "</body></html>";
                res.setStatus(errorStatus.intValue());
                res.getWriter().println(output);
            }
        } else {
            res.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
    }

    /**
     * Handles a specific error code.
     *
     * <p>Extracted from OpenCmsServlet.handle() (lines 395-444):
     * For 404 errors:
     * <ol>
     *   <li>Initialize CmsObject for export user</li>
     *   <li>Check for static export data</li>
     *   <li>If export data exists, perform static export</li>
     *   <li>Otherwise open error handler page</li>
     * </ol>
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @param errorCode the HTTP error code
     * @throws IOException if an I/O error occurs
     * @throws ServletException if a servlet error occurs
     */
    public void handleError(HttpServletRequest req, HttpServletResponse res, int errorCode)
    throws IOException, ServletException {

        switch (errorCode) {
            case HttpServletResponse.SC_NOT_FOUND:
                handle404(req, res);
                break;
            default:
                openErrorHandler(req, res, errorCode);
        }
    }

    /**
     * Handles exception-based errors from resource processing.
     *
     * <p>Extracted from OpenCmsCore.errorHandling() (lines 2850+).
     * This handles errors thrown during showResource(), invokeGwtService(), etc.
     *
     * @param cms the CmsObject (may be null)
     * @param req the HTTP request
     * @param res the HTTP response
     * @param t the throwable
     */
    public void handleException(CmsObject cms, HttpServletRequest req, HttpServletResponse res, Throwable t) {

        CmsFlexController.removeController(req);
        req.removeAttribute(CmsJspStandardContextBean.ATTRIBUTE_NAME);

        boolean canWrite = !res.isCommitted() && !res.containsHeader("Location");

        if (t instanceof ServletException) {
            ServletException s = (ServletException)t;
            if (s.getRootCause() != null) {
                t = s.getRootCause();
            }
            if (CmsJspLoader.isJasperCompilerException(t)) {
                LOG.error(t.getLocalizedMessage());
            } else {
                LOG.error(t.getLocalizedMessage(), t);
            }
        }

        int status = determineStatusCode(t, cms);

        if (canWrite) {
            res.setStatus(status);
            try {
                res.sendError(status, t.getLocalizedMessage());
            } catch (IOException e) {
                LOG.error("Error sending error response", e);
            }
        }
    }

    /**
     * Determines the HTTP status code for a given exception.
     *
     * <p>Maps exception types to HTTP status codes:
     * <ul>
     *   <li>{@code CmsVfsResourceNotFoundException} -> 404</li>
     *   <li>{@code CmsSecurityException} -> 403 (guest) or 401 (authenticated)</li>
     *   <li>Other exceptions -> 500</li>
     * </ul>
     *
     * @param t the throwable
     * @param cms the CmsObject (may be null, used to check if user is guest)
     * @return the HTTP status code
     */
    public int determineStatusCode(Throwable t, CmsObject cms) {

        if (t instanceof CmsVfsResourceNotFoundException) {
            return HttpServletResponse.SC_NOT_FOUND;
        }
        if (t instanceof CmsSecurityException) {
            boolean isGuest = (cms != null) && cms.getRequestContext().getCurrentUser().isGuestUser();
            if (isGuest) {
                return HttpServletResponse.SC_UNAUTHORIZED;
            }
            return HttpServletResponse.SC_FORBIDDEN;
        }
        return HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
    }

    /**
     * Handles 404 errors with static export support.
     *
     * <p>Extracted from OpenCmsServlet.handle() case 404 (lines 407-440).
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @throws IOException if an I/O error occurs
     * @throws ServletException if a servlet error occurs
     */
    private void handle404(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {

        CmsObject cms = null;
        CmsStaticExportData exportData = null;
        try {
            cms = OpenCms.initCmsObject(OpenCms.getDefaultUsers().getUserExport());
            exportData = OpenCms.getStaticExportManager().getExportData(req, cms);
        } catch (CmsException e) {
            if (LOG.isWarnEnabled()) {
                LOG.warn(
                    org.opencms.main.Messages.get().getBundle().key(
                        org.opencms.main.Messages.LOG_INIT_CMSOBJECT_IN_HANDLER_2,
                        "404",
                        OpenCmsCore.getPathInfo(req)),
                    e);
            }
        }
        if (exportData != null) {
            try {
                CmsStaticExportRequest exportReq = new CmsStaticExportRequest(req, exportData);
                res.setStatus(OpenCms.getStaticExportManager().export(exportReq, res, cms, exportData));
            } catch (Throwable t) {
                if (LOG.isWarnEnabled()) {
                    LOG.warn(
                        org.opencms.main.Messages.get().getBundle().key(
                            org.opencms.main.Messages.LOG_ERROR_EXPORT_1,
                            exportData),
                        t);
                }
                openErrorHandler(req, res, HttpServletResponse.SC_NOT_FOUND);
            }
        } else {
            openErrorHandler(req, res, HttpServletResponse.SC_NOT_FOUND);
        }
    }

    /**
     * Opens a VFS-based error handler page.
     *
     * <p>Extracted from OpenCmsServlet.openErrorHandler() (lines 515-560).
     * Loads error page from VFS path /system/handler/handle/XXX.html
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @param errorCode the HTTP error code
     * @throws IOException if an I/O error occurs
     */
    private void openErrorHandler(HttpServletRequest req, HttpServletResponse res, int errorCode) throws IOException {

        String handlerUri = HANDLE_VFS_PATH + errorCode + HANDLE_VFS_SUFFIX;
        req.setAttribute(CmsRequestUtil.ATTRIBUTE_ERRORCODE, Integer.valueOf(errorCode));
        CmsObject cms;
        try {
            cms = OpenCms.initCmsObject(OpenCms.getDefaultUsers().getUserGuest());
            cms.getRequestContext().setSecureRequest(OpenCms.getSiteManager().usesSecureSite(req));
        } catch (CmsException e) {
            LOG.warn("Could not initialize CmsObject for error handler (code=" + errorCode + ", uri=" + handlerUri + ")", e);
            if (!res.isCommitted()) {
                res.sendError(errorCode, e.getLocalizedMessage());
            }
            return;
        }
        try {
            cms.getRequestContext().setUri(handlerUri);
            CmsFile file = cms.readFile(handlerUri, CmsResourceFilter.IGNORE_EXPIRATION);
            OpenCms.getResourceManager().loadResource(cms, file, req, res);
        } catch (Exception e) {
            LOG.warn("Could not load VFS error page (code=" + errorCode + ", uri=" + handlerUri + ")", e);
            if (!res.isCommitted()) {
                res.sendError(errorCode, e.getLocalizedMessage());
            }
        }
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
