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

package org.opencms.microservices;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.security.Principal;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import javax.servlet.AsyncContext;
import javax.servlet.DispatcherType;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletContext;
import javax.servlet.ServletException;
import javax.servlet.ServletInputStream;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.servlet.http.HttpUpgradeHandler;
import javax.servlet.http.Part;

/**
 * Minimal mock implementation of {@link HttpServletRequest} for unit testing microservices.
 *
 * <p>Provides just enough behavior for testing the request routing, context management,
 * and parameter extraction that occurs in the gateway and service layers.</p>
 */
public class MockHttpServletRequest implements HttpServletRequest {

    private final String m_requestUri;
    private final String m_queryString;
    private final String m_method;
    private final Map<String, String> m_headers;
    private final Map<String, Object> m_attributes;
    private final Map<String, String> m_parameters;
    private String m_pathInfo;
    private String m_contextPath;
    private String m_serverName;
    private int m_serverPort;

    /**
     * Creates a mock request with the given URI and query string.
     *
     * @param requestUri the request URI
     * @param queryString the query string, or {@code null}
     */
    public MockHttpServletRequest(String requestUri, String queryString) {

        this(requestUri, queryString, "GET");
    }

    /**
     * Creates a mock request with the given URI, query string, and HTTP method.
     *
     * @param requestUri the request URI
     * @param queryString the query string, or {@code null}
     * @param method the HTTP method
     */
    public MockHttpServletRequest(String requestUri, String queryString, String method) {

        m_requestUri = requestUri;
        m_queryString = queryString;
        m_method = method;
        m_headers = new HashMap<>();
        m_attributes = new HashMap<>();
        m_parameters = new HashMap<>();
        m_pathInfo = requestUri;
        m_contextPath = "";
        m_serverName = "localhost";
        m_serverPort = 80;
    }

    /**
     * Sets a request header.
     *
     * @param name the header name
     * @param value the header value
     */
    public void setHeader(String name, String value) {

        m_headers.put(name, value);
    }

    /**
     * Sets the path info.
     *
     * @param pathInfo the path info
     */
    public void setPathInfo(String pathInfo) {

        m_pathInfo = pathInfo;
    }

    /**
     * Sets the context path.
     *
     * @param contextPath the context path
     */
    public void setContextPath(String contextPath) {

        m_contextPath = contextPath;
    }

    /**
     * Sets a request parameter.
     *
     * @param name the parameter name
     * @param value the parameter value
     */
    public void setParameter(String name, String value) {

        m_parameters.put(name, value);
    }

    @Override
    public String getAuthType() { return null; }

    @Override
    public Cookie[] getCookies() { return new Cookie[0]; }

    @Override
    public long getDateHeader(String name) { return -1; }

    @Override
    public String getHeader(String name) { return m_headers.get(name); }

    @Override
    public Enumeration<String> getHeaders(String name) {
        String val = m_headers.get(name);
        return val != null ? Collections.enumeration(Collections.singletonList(val)) : Collections.emptyEnumeration();
    }

    @Override
    public Enumeration<String> getHeaderNames() { return Collections.enumeration(m_headers.keySet()); }

    @Override
    public int getIntHeader(String name) { return -1; }

    @Override
    public String getMethod() { return m_method; }

    @Override
    public String getPathInfo() { return m_pathInfo; }

    @Override
    public String getPathTranslated() { return null; }

    @Override
    public String getContextPath() { return m_contextPath; }

    @Override
    public String getQueryString() { return m_queryString; }

    @Override
    public String getRemoteUser() { return null; }

    @Override
    public boolean isUserInRole(String role) { return false; }

    @Override
    public Principal getUserPrincipal() { return null; }

    @Override
    public String getRequestedSessionId() { return null; }

    @Override
    public String getRequestURI() { return m_requestUri; }

    @Override
    public StringBuffer getRequestURL() { return new StringBuffer("http://" + m_serverName + m_requestUri); }

    @Override
    public String getServletPath() { return ""; }

    @Override
    public HttpSession getSession(boolean create) { return null; }

    @Override
    public HttpSession getSession() { return null; }

    @Override
    public String changeSessionId() { return null; }

    @Override
    public boolean isRequestedSessionIdValid() { return false; }

    @Override
    public boolean isRequestedSessionIdFromCookie() { return false; }

    @Override
    public boolean isRequestedSessionIdFromURL() { return false; }

    @Override
    public boolean isRequestedSessionIdFromUrl() { return false; }

    @Override
    public boolean authenticate(HttpServletResponse response) { return false; }

    @Override
    public void login(String username, String password) {}

    @Override
    public void logout() {}

    @Override
    public Collection<Part> getParts() { return Collections.emptyList(); }

    @Override
    public Part getPart(String name) { return null; }

    @Override
    public <T extends HttpUpgradeHandler> T upgrade(Class<T> handlerClass) { return null; }

    @Override
    public Object getAttribute(String name) { return m_attributes.get(name); }

    @Override
    public Enumeration<String> getAttributeNames() { return Collections.enumeration(m_attributes.keySet()); }

    @Override
    public String getCharacterEncoding() { return "UTF-8"; }

    @Override
    public void setCharacterEncoding(String env) {}

    @Override
    public int getContentLength() { return -1; }

    @Override
    public long getContentLengthLong() { return -1; }

    @Override
    public String getContentType() { return null; }

    @Override
    public ServletInputStream getInputStream() { return null; }

    @Override
    public String getParameter(String name) { return m_parameters.get(name); }

    @Override
    public Enumeration<String> getParameterNames() { return Collections.enumeration(m_parameters.keySet()); }

    @Override
    public String[] getParameterValues(String name) {
        String val = m_parameters.get(name);
        return val != null ? new String[]{val} : null;
    }

    @Override
    public Map<String, String[]> getParameterMap() {
        Map<String, String[]> result = new HashMap<>();
        for (Map.Entry<String, String> entry : m_parameters.entrySet()) {
            result.put(entry.getKey(), new String[]{entry.getValue()});
        }
        return result;
    }

    @Override
    public String getProtocol() { return "HTTP/1.1"; }

    @Override
    public String getScheme() { return "http"; }

    @Override
    public String getServerName() { return m_serverName; }

    @Override
    public int getServerPort() { return m_serverPort; }

    @Override
    public BufferedReader getReader() { return null; }

    @Override
    public String getRemoteAddr() { return "127.0.0.1"; }

    @Override
    public String getRemoteHost() { return "localhost"; }

    @Override
    public void setAttribute(String name, Object o) { m_attributes.put(name, o); }

    @Override
    public void removeAttribute(String name) { m_attributes.remove(name); }

    @Override
    public Locale getLocale() { return Locale.ENGLISH; }

    @Override
    public Enumeration<Locale> getLocales() { return Collections.enumeration(Collections.singletonList(Locale.ENGLISH)); }

    @Override
    public boolean isSecure() { return false; }

    @Override
    public RequestDispatcher getRequestDispatcher(String path) { return null; }

    @Override
    public String getRealPath(String path) { return null; }

    @Override
    public int getRemotePort() { return 0; }

    @Override
    public String getLocalName() { return "localhost"; }

    @Override
    public String getLocalAddr() { return "127.0.0.1"; }

    @Override
    public int getLocalPort() { return 80; }

    @Override
    public ServletContext getServletContext() { return null; }

    @Override
    public AsyncContext startAsync() { return null; }

    @Override
    public AsyncContext startAsync(ServletRequest servletRequest, ServletResponse servletResponse) { return null; }

    @Override
    public boolean isAsyncStarted() { return false; }

    @Override
    public boolean isAsyncSupported() { return false; }

    @Override
    public AsyncContext getAsyncContext() { return null; }

    @Override
    public DispatcherType getDispatcherType() { return DispatcherType.REQUEST; }
}
