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

package org.opencms.microservices.common;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable response wrapper used by all microservices to communicate results.
 *
 * <p>Encapsulates the HTTP status code, response headers, and an optional body or redirect URL.
 * This replaces direct {@code HttpServletResponse} manipulation that occurs throughout the
 * original servlet code (e.g., {@code res.sendError()}, {@code res.sendRedirect()},
 * {@code res.setHeader()}, {@code res.setStatus()}).</p>
 *
 * @since 18.0
 */
public class CmsServiceResponse {

    /** Standard response indicating successful processing with no redirect. */
    public static final CmsServiceResponse OK = new CmsServiceResponse(200, null, null);

    private final int m_statusCode;
    private final String m_redirectUrl;
    private final String m_errorMessage;
    private final Map<String, String> m_headers;

    /**
     * Creates a new service response with the given status code and optional redirect/error info.
     *
     * @param statusCode the HTTP status code
     * @param redirectUrl the redirect URL, or {@code null} if no redirect
     * @param errorMessage the error message, or {@code null} if no error
     */
    public CmsServiceResponse(int statusCode, String redirectUrl, String errorMessage) {

        m_statusCode = statusCode;
        m_redirectUrl = redirectUrl;
        m_errorMessage = errorMessage;
        m_headers = new LinkedHashMap<>();
    }

    /**
     * Creates a redirect response (HTTP 302).
     *
     * <p>Equivalent to {@code HttpServletResponse.sendRedirect(url)} calls in the original servlets,
     * such as in {@code OpenCmsCore.showResource()} at line 2287.</p>
     *
     * @param url the URL to redirect to
     * @return a new redirect response
     */
    public static CmsServiceResponse redirect(String url) {

        return new CmsServiceResponse(302, url, null);
    }

    /**
     * Creates a permanent redirect response (HTTP 301).
     *
     * <p>Equivalent to the permanent redirect handling in {@code OpenCmsCore.showResource()}
     * at lines 2307-2311 where {@code SC_MOVED_PERMANENTLY} is used.</p>
     *
     * @param url the URL to redirect to
     * @return a new permanent redirect response
     */
    public static CmsServiceResponse permanentRedirect(String url) {

        return new CmsServiceResponse(301, url, null);
    }

    /**
     * Creates an error response with the given HTTP status code and message.
     *
     * <p>Equivalent to {@code HttpServletResponse.sendError(status, message)} calls
     * throughout the original servlets.</p>
     *
     * @param statusCode the HTTP error status code
     * @param message the error message
     * @return a new error response
     */
    public static CmsServiceResponse error(int statusCode, String message) {

        return new CmsServiceResponse(statusCode, null, message);
    }

    /**
     * Creates a forbidden response (HTTP 403).
     *
     * <p>Equivalent to {@code res.sendError(HttpServletResponse.SC_FORBIDDEN)} calls,
     * such as in {@code OpenCmsServlet.doGet()} at line 342.</p>
     *
     * @return a new forbidden response
     */
    public static CmsServiceResponse forbidden() {

        return new CmsServiceResponse(403, null, "Forbidden");
    }

    /**
     * Creates an unauthorized response (HTTP 401).
     *
     * <p>Equivalent to the 401 handling in {@code OpenCmsCore.invokeGwtService()}
     * at lines 2220-2227.</p>
     *
     * @param message the error message
     * @return a new unauthorized response
     */
    public static CmsServiceResponse unauthorized(String message) {

        return new CmsServiceResponse(401, null, message);
    }

    /**
     * Creates an internal server error response (HTTP 500).
     *
     * <p>Equivalent to the 500 handling in {@code OpenCmsCore.invokeGwtService()}
     * at lines 2231-2238 and {@code CmsUIServlet.service()} at lines 361-368.</p>
     *
     * @param message the error message
     * @return a new internal server error response
     */
    public static CmsServiceResponse internalError(String message) {

        return new CmsServiceResponse(500, null, message);
    }

    /**
     * Returns the HTTP status code for this response.
     *
     * @return the status code
     */
    public int getStatusCode() {

        return m_statusCode;
    }

    /**
     * Returns the redirect URL, or {@code null} if this is not a redirect response.
     *
     * @return the redirect URL
     */
    public String getRedirectUrl() {

        return m_redirectUrl;
    }

    /**
     * Returns the error message, or {@code null} if this is not an error response.
     *
     * @return the error message
     */
    public String getErrorMessage() {

        return m_errorMessage;
    }

    /**
     * Returns whether this response represents a redirect.
     *
     * @return {@code true} if this is a redirect response
     */
    public boolean isRedirect() {

        return m_redirectUrl != null;
    }

    /**
     * Returns whether this response represents an error.
     *
     * @return {@code true} if the status code indicates an error (>= 400)
     */
    public boolean isError() {

        return m_statusCode >= 400;
    }

    /**
     * Returns whether this response represents a successful operation.
     *
     * @return {@code true} if the status code is in the 2xx range
     */
    public boolean isSuccess() {

        return (m_statusCode >= 200) && (m_statusCode < 300);
    }

    /**
     * Adds a response header.
     *
     * <p>Equivalent to {@code HttpServletResponse.setHeader()} calls,
     * such as the server version header set in {@code OpenCmsServlet.doGet()}
     * at line 332.</p>
     *
     * @param name the header name
     * @param value the header value
     * @return this response for chaining
     */
    public CmsServiceResponse withHeader(String name, String value) {

        m_headers.put(name, value);
        return this;
    }

    /**
     * Returns an unmodifiable view of the response headers.
     *
     * @return the response headers
     */
    public Map<String, String> getHeaders() {

        return Collections.unmodifiableMap(m_headers);
    }
}
