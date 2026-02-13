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

import org.opencms.ade.configuration.CmsADEConfigData;
import org.opencms.main.CmsDuplicateRemovingLogBuffer;
import org.opencms.util.CmsUUID;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import javax.servlet.http.HttpServletRequest;

/**
 * Request-scoped context that replaces the thread-local stacks from {@code OpenCmsServlet}.
 *
 * <p>In the original servlet architecture, request state was maintained via
 * {@code CmsThreadLocalStack<HttpServletRequest>} and {@code CmsThreadLocalStack<RequestCache>}.
 * This class consolidates that state into a single request-scoped object that can be
 * passed explicitly through the microservice call chain, eliminating thread-local coupling.</p>
 *
 * <p>This is functionally equivalent to the combination of:
 * <ul>
 *   <li>{@code OpenCmsServlet.currentRequestStack} (thread-local HTTP request)</li>
 *   <li>{@code OpenCmsServlet.requestCacheStack} (thread-local request cache)</li>
 *   <li>{@code OpenCmsServlet.activeRequests} (concurrent map of active request info)</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsRequestScope implements AutoCloseable {

    private final CmsUUID m_requestId;
    private final HttpServletRequest m_request;
    private final long m_startTime;
    private final long m_threadId;
    private final String m_requestUri;
    private final Map<String, CmsADEConfigData> m_configCache;
    private final Map<String, Object> m_attributes;
    private final CmsDuplicateRemovingLogBuffer m_logBuffer;

    /**
     * Creates a new request scope for the given HTTP request.
     *
     * <p>Mirrors the initialization that occurs in {@code OpenCmsServlet.doGet()} at lines 318-325,
     * where a new RequestCache is pushed, a RequestInfo is created, and a unique request ID is generated.</p>
     *
     * @param request the current HTTP servlet request
     */
    public CmsRequestScope(HttpServletRequest request) {

        m_requestId = new CmsUUID();
        m_request = request;
        m_startTime = System.currentTimeMillis();
        m_threadId = Thread.currentThread().getId();
        m_requestUri = request.getRequestURL().toString()
            + (request.getQueryString() != null ? "?" + request.getQueryString() : "");
        m_configCache = new HashMap<>();
        m_attributes = new HashMap<>();
        m_logBuffer = new CmsDuplicateRemovingLogBuffer();
    }

    /**
     * Returns the unique identifier for this request.
     *
     * <p>Equivalent to the {@code requestId} generated via {@code new CmsUUID()} in
     * {@code OpenCmsServlet.doGet()} at line 321.</p>
     *
     * @return the request UUID
     */
    public CmsUUID getRequestId() {

        return m_requestId;
    }

    /**
     * Returns the HTTP servlet request associated with this scope.
     *
     * <p>Equivalent to the request pushed onto {@code OpenCmsServlet.currentRequestStack}
     * at line 319 of {@code doGet()}.</p>
     *
     * @return the HTTP servlet request
     */
    public HttpServletRequest getRequest() {

        return m_request;
    }

    /**
     * Returns the start time of this request in milliseconds since epoch.
     *
     * <p>Equivalent to {@code RequestInfo.getStartTime()} from
     * {@code OpenCmsServlet.RequestInfo}.</p>
     *
     * @return the request start time
     */
    public long getStartTime() {

        return m_startTime;
    }

    /**
     * Returns the ID of the thread handling this request.
     *
     * <p>Equivalent to {@code RequestInfo.getThreadId()} from
     * {@code OpenCmsServlet.RequestInfo}.</p>
     *
     * @return the thread ID
     */
    public long getThreadId() {

        return m_threadId;
    }

    /**
     * Returns the full URI of the request including query string.
     *
     * <p>Equivalent to {@code RequestInfo.getUri()} from
     * {@code OpenCmsServlet.RequestInfo}.</p>
     *
     * @return the request URI with query string
     */
    public String getRequestUri() {

        return m_requestUri;
    }

    /**
     * Adds a log message to the request-scoped log buffer.
     *
     * <p>Equivalent to {@code RequestCache.addLog()} from
     * {@code OpenCmsServlet.RequestCache}.</p>
     *
     * @param channel the log channel
     * @param level the log level
     * @param message the log message
     */
    public void addLog(String channel, String level, String message) {

        m_logBuffer.add(channel, level, message);
    }

    /**
     * Gets the attribute for the given key.
     *
     * <p>Equivalent to {@code RequestCache.getAttribute(String)} from
     * {@code OpenCmsServlet.RequestCache}.</p>
     *
     * @param key the attribute key
     * @return the attribute value, or {@code null} if not set
     */
    public Object getAttribute(String key) {

        return m_attributes.get(key);
    }

    /**
     * Gets the stored attribute for the given key, or lazily initializes it with the given
     * provider function if it doesn't exist yet.
     *
     * <p>Equivalent to {@code RequestCache.getAttribute(String, Function)} from
     * {@code OpenCmsServlet.RequestCache}.</p>
     *
     * @param key the attribute key
     * @param provider the function to lazily initialize the entry
     * @return the attribute value
     */
    public Object getAttribute(String key, Function<String, Object> provider) {

        return m_attributes.computeIfAbsent(key, provider);
    }

    /**
     * Sets the attribute for the given key.
     *
     * <p>Equivalent to {@code RequestCache.setAttribute()} from
     * {@code OpenCmsServlet.RequestCache}.</p>
     *
     * @param key the attribute key
     * @param value the attribute value
     */
    public void setAttribute(String key, Object value) {

        m_attributes.put(key, value);
    }

    /**
     * Gets the cached sitemap configuration data for the given key.
     *
     * <p>Equivalent to {@code RequestCache.getCachedConfig()} from
     * {@code OpenCmsServlet.RequestCache}.</p>
     *
     * @param key the cache key
     * @return the cached configuration data, or {@code null} if not cached
     */
    public CmsADEConfigData getCachedConfig(String key) {

        return m_configCache.get(key);
    }

    /**
     * Sets the cached sitemap configuration data for the given key.
     *
     * <p>Equivalent to {@code RequestCache.setCachedConfig()} from
     * {@code OpenCmsServlet.RequestCache}.</p>
     *
     * @param key the cache key
     * @param config the sitemap configuration to cache
     */
    public void setCachedConfig(String key, CmsADEConfigData config) {

        m_configCache.put(key, config);
    }

    /**
     * Closes this request scope, flushing any buffered log messages.
     *
     * <p>Equivalent to the finally block in {@code OpenCmsServlet.doGet()} at lines 365-369,
     * where {@code requestCacheStack.pop().close()} is called to flush log buffers
     * and clean up request state.</p>
     */
    @Override
    public void close() {

        m_logBuffer.flush();
    }
}
