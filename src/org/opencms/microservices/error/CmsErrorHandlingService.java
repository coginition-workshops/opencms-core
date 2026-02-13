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

import org.opencms.file.CmsObject;
import org.opencms.jsp.util.CmsJspStatusBean;
import org.opencms.main.CmsException;
import org.opencms.main.CmsLog;
import org.opencms.main.Messages;
import org.opencms.main.OpenCms;
import org.opencms.main.OpenCmsCore;
import org.opencms.microservices.common.CmsServiceResponse;
import org.opencms.staticexport.CmsStaticExportData;
import org.opencms.staticexport.CmsStaticExportRequest;
import org.opencms.util.CmsStringUtil;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * Error handling microservice that extracts error page serving logic from the monolithic servlet.
 *
 * <p>This service migrates the error handling from:
 * <ul>
 *   <li>{@code OpenCmsServletErrorHandler.doGet()} (lines 71-101) - main error handling</li>
 *   <li>{@code OpenCmsServletErrorHandler.service()} (lines 115-132) - HTTP method filtering</li>
 *   <li>{@code OpenCmsServlet.handle()} (lines 395-444) - 404 handler with static export</li>
 *   <li>{@code OpenCmsServlet.openErrorHandler()} (lines 515-560) - VFS error page loading</li>
 * </ul>
 *
 * <p>The error handler servlet is mapped to {@code /opencms-errorhandler/*} and is
 * triggered by the container's error-page configuration in web.xml:
 * <ul>
 *   <li>404 → {@code /opencms-errorhandler/handle404}</li>
 *   <li>500 → {@code /opencms-errorhandler/handle500}</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsErrorHandlingService {

    private static final Log LOG = CmsLog.getLog(CmsErrorHandlingService.class);

    private static final Set<String> DEFAULT_METHODS = new HashSet<>(Arrays.asList("GET", "HEAD", "POST"));

    private static final String HANDLE_VFS_PATH = "/system/handler/handle";
    private static final String HANDLE_VFS_SUFFIX = ".html";

    /**
     * Creates a new error handling service.
     */
    public CmsErrorHandlingService() {

    }

    /**
     * Handles an error page request.
     *
     * <p>This is a direct migration of {@code OpenCmsServletErrorHandler.doGet()} (lines 71-101).
     * The processing flow:
     * <ol>
     *   <li>Check for error status code in request attributes</li>
     *   <li>If status code is present and runlevel is sufficient, delegate to normal servlet processing</li>
     *   <li>If runlevel is insufficient, render a simple HTML error page</li>
     *   <li>If no status code is present, return HTTP 403 (invalid request)</li>
     * </ol></p>
     *
     * @param req the current HTTP request
     * @param res the current HTTP response
     * @return the service response
     * @throws IOException if writing the response fails
     */
    public CmsServiceResponse handleError(HttpServletRequest req, HttpServletResponse res) throws IOException {

        Integer errorStatus = (Integer)req.getAttribute(CmsJspStatusBean.ERROR_STATUS_CODE);
        if (errorStatus != null) {
            if (OpenCms.getRunLevel() > OpenCms.RUNLEVEL_3_SHELL_ACCESS) {
                return null;
            } else {
                String errorMessage = (String)req.getAttribute(CmsJspStatusBean.ERROR_MESSAGE);
                if (CmsStringUtil.isEmptyOrWhitespaceOnly(errorMessage)) {
                    errorMessage = "";
                }
                String output = "<html><body>"
                    + CmsStringUtil.escapeHtml(
                        Messages.get().getBundle().key(
                            Messages.ERR_OPENCMS_NOT_INITIALIZED_2,
                            errorStatus,
                            errorMessage))
                    + "</body></html>";
                res.setStatus(errorStatus.intValue());
                res.getWriter().println(output);
                return CmsServiceResponse.error(errorStatus.intValue(), errorMessage);
            }
        } else {
            res.sendError(HttpServletResponse.SC_FORBIDDEN);
            return CmsServiceResponse.forbidden();
        }
    }

    /**
     * Determines whether the given HTTP method should receive full error page processing.
     *
     * <p>Mirrors {@code OpenCmsServletErrorHandler.service()} (lines 115-132).
     * Only GET, HEAD, and POST methods receive full error page handling.
     * For other methods (e.g., PROPFIND for WebDAV), only the original error status
     * code is set to avoid breaking clients that rely on specific status codes.</p>
     *
     * @param method the HTTP method
     * @return {@code true} if the method should receive full error handling
     */
    public boolean isDefaultMethod(String method) {

        return DEFAULT_METHODS.contains(method);
    }

    /**
     * Handles the error for non-default HTTP methods.
     *
     * <p>For methods like PROPFIND (WebDAV), the original error status code is preserved
     * without attempting to serve an error page. This prevents breaking WebDAV clients
     * that rely on status 404 for PROPFIND requests to nonexistent resources.</p>
     *
     * @param req the current HTTP request
     * @param res the current HTTP response
     * @return the service response
     */
    public CmsServiceResponse handleNonDefaultMethodError(HttpServletRequest req, HttpServletResponse res) {

        Integer errorStatus = (Integer)req.getAttribute(CmsJspStatusBean.ERROR_STATUS_CODE);
        if (errorStatus != null) {
            res.setStatus(errorStatus.intValue());
            return CmsServiceResponse.error(errorStatus.intValue(), "");
        }
        return CmsServiceResponse.OK;
    }

    /**
     * Handles a 404 error with static export support.
     *
     * <p>Mirrors {@code OpenCmsServlet.handle()} (lines 395-444) for the 404 case.
     * The handler attempts static export before falling back to the error page:
     * <ol>
     *   <li>Initialize a CmsObject with the export user</li>
     *   <li>Get static export data for the request</li>
     *   <li>If export data exists, create a static export request and export the resource</li>
     *   <li>If export fails or no data, fall through to the error page</li>
     * </ol></p>
     *
     * @param req the current HTTP request
     * @param res the current HTTP response
     * @return the service response
     */
    public CmsServiceResponse handle404(HttpServletRequest req, HttpServletResponse res) {

        CmsObject cms = null;
        CmsStaticExportData exportData = null;
        try {
            cms = OpenCms.initCmsObject(OpenCms.getDefaultUsers().getUserExport());
            exportData = OpenCms.getStaticExportManager().getExportData(req, cms);
        } catch (CmsException e) {
            if (LOG.isWarnEnabled()) {
                LOG.warn(
                    Messages.get().getBundle().key(
                        Messages.LOG_INIT_CMSOBJECT_IN_HANDLER_2,
                        "404",
                        OpenCmsCore.getPathInfo(req)),
                    e);
            }
        }
        if (exportData != null) {
            try {
                CmsStaticExportRequest exportReq = new CmsStaticExportRequest(req, exportData);
                int status = OpenCms.getStaticExportManager().export(exportReq, res, cms, exportData);
                res.setStatus(status);
                return new CmsServiceResponse(status, null, null);
            } catch (Throwable t) {
                if (LOG.isWarnEnabled()) {
                    LOG.warn(Messages.get().getBundle().key(Messages.LOG_ERROR_EXPORT_1, exportData), t);
                }
            }
        }
        return null;
    }

    /**
     * Returns the VFS path for an error handler page.
     *
     * <p>Mirrors the path construction in {@code OpenCmsServlet.openErrorHandler()}
     * at lines 518-519. Error handler pages are stored in the VFS at
     * {@code /system/handler/handle<errorCode>.html}.</p>
     *
     * @param errorCode the HTTP error code
     * @return the VFS path for the error handler
     */
    public String getErrorHandlerVfsPath(int errorCode) {

        return HANDLE_VFS_PATH + errorCode + HANDLE_VFS_SUFFIX;
    }
}
