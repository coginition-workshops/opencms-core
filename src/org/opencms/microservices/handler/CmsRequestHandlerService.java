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

package org.opencms.microservices.handler;

import org.opencms.main.CmsLog;
import org.opencms.main.I_CmsRequestHandler;
import org.opencms.main.OpenCmsCore;
import org.opencms.main.OpenCmsServlet;

import java.io.IOException;
import java.util.function.Function;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * Request handler microservice that extracts the configurable request handler invocation
 * from the monolithic servlet.
 *
 * <p>This service migrates {@code OpenCmsServlet.invokeHandler()} (lines 486-502).
 * Request handlers are configurable components that handle special request paths
 * under {@code /handle/*}. They are used for functionality like:
 * <ul>
 *   <li>Static export triggers (404 handler)</li>
 *   <li>Custom request processing</li>
 * </ul>
 *
 * <p>Handler resolution follows the original logic:
 * <ol>
 *   <li>Extract the handler name from the path after {@code /handle}</li>
 *   <li>Look up the handler from {@code OpenCmsCore.getRequestHandler()}</li>
 *   <li>If not found and name contains '/', try matching the first path fragment only
 *       (e.g., {@code /handle/foo/bar} matches handler "foo")</li>
 *   <li>If found, call {@code handler.handle(req, res, name)}</li>
 *   <li>If not found, log a warning</li>
 * </ol>
 *
 * @since 18.0
 */
public class CmsRequestHandlerService {

    private static final Log LOG = CmsLog.getLog(CmsRequestHandlerService.class);

    private final Function<String, I_CmsRequestHandler> m_handlerResolver;

    /**
     * Creates a new request handler service with an injected handler resolver.
     *
     * <p>In the monolithic architecture, handlers were resolved via
     * {@code OpenCmsCore.getInstance().getRequestHandler(name)}. In the microservices
     * architecture, the resolver function is injected to decouple from the singleton.</p>
     *
     * @param handlerResolver function that resolves a handler by name
     */
    public CmsRequestHandlerService(Function<String, I_CmsRequestHandler> handlerResolver) {

        m_handlerResolver = handlerResolver;
    }

    /**
     * Invokes the appropriate request handler for the given request.
     *
     * <p>This is a direct migration of {@code OpenCmsServlet.invokeHandler()} (lines 486-502).
     * The handler resolution supports path fragment matching, where if the full path
     * doesn't match a handler, the first path segment is tried.</p>
     *
     * <p>For example, with path {@code /handle/foo/bar/baz}:
     * <ol>
     *   <li>First tries handler name "foo/bar/baz"</li>
     *   <li>If not found, tries handler name "foo"</li>
     * </ol></p>
     *
     * @param req the current HTTP request
     * @param res the current HTTP response
     * @throws IOException if an I/O error occurs
     * @throws ServletException if a servlet error occurs
     */
    public void invokeHandler(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {

        String pathInfo = OpenCmsCore.getPathInfo(req);
        String name = pathInfo.substring(OpenCmsServlet.HANDLE_PATH.length());
        I_CmsRequestHandler handler = m_handlerResolver.apply(name);
        if ((handler == null) && name.contains("/")) {
            name = name.substring(0, name.indexOf("/"));
            handler = m_handlerResolver.apply(name);
        }
        if (handler != null) {
            handler.handle(req, res, name);
        } else {
            LOG.warn("Invalid request handler call: " + pathInfo);
            res.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    /**
     * Resolves the request handler for the given path without invoking it.
     *
     * <p>Follows the same resolution logic as {@link #invokeHandler} but returns
     * the resolved handler and name without executing.</p>
     *
     * @param pathInfo the full path info from the request
     * @return the resolved handler, or {@code null} if not found
     */
    public I_CmsRequestHandler resolveHandler(String pathInfo) {

        String name = pathInfo.substring(OpenCmsServlet.HANDLE_PATH.length());
        I_CmsRequestHandler handler = m_handlerResolver.apply(name);
        if ((handler == null) && name.contains("/")) {
            name = name.substring(0, name.indexOf("/"));
            handler = m_handlerResolver.apply(name);
        }
        return handler;
    }

    /**
     * Extracts the handler name from the given path info.
     *
     * <p>Mirrors the name extraction in {@code OpenCmsServlet.invokeHandler()} at lines 488-494.
     * If the full name doesn't match a handler and contains '/', the first segment is returned.</p>
     *
     * @param pathInfo the full path info
     * @return the resolved handler name
     */
    public String resolveHandlerName(String pathInfo) {

        String name = pathInfo.substring(OpenCmsServlet.HANDLE_PATH.length());
        I_CmsRequestHandler handler = m_handlerResolver.apply(name);
        if ((handler == null) && name.contains("/")) {
            name = name.substring(0, name.indexOf("/"));
        }
        return name;
    }
}
