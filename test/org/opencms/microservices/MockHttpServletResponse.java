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

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import javax.servlet.ServletOutputStream;
import javax.servlet.WriteListener;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletResponse;

/**
 * Minimal mock implementation of {@link HttpServletResponse} for unit testing microservices.
 *
 * <p>Captures response status, headers, redirects, and error codes for verification
 * in test assertions.</p>
 */
public class MockHttpServletResponse implements HttpServletResponse {

    private int m_status = 200;
    private String m_redirectUrl;
    private int m_errorCode;
    private String m_errorMessage;
    private String m_contentType;
    private final Map<String, String> m_headers = new HashMap<>();
    private final StringWriter m_writer = new StringWriter();
    private boolean m_committed;

    public int getStatus() { return m_status; }

    public String getRedirectUrl() { return m_redirectUrl; }

    public int getErrorCode() { return m_errorCode; }

    public String getErrorMessage() { return m_errorMessage; }

    public Map<String, String> getResponseHeaders() { return Collections.unmodifiableMap(m_headers); }

    public String getWrittenContent() { return m_writer.toString(); }

    @Override
    public void addCookie(Cookie cookie) {}

    @Override
    public boolean containsHeader(String name) { return m_headers.containsKey(name); }

    @Override
    public String encodeURL(String url) { return url; }

    @Override
    public String encodeRedirectURL(String url) { return url; }

    @Override
    public String encodeUrl(String url) { return url; }

    @Override
    public String encodeRedirectUrl(String url) { return url; }

    @Override
    public void sendError(int sc, String msg) throws IOException {
        m_errorCode = sc;
        m_errorMessage = msg;
        m_status = sc;
        m_committed = true;
    }

    @Override
    public void sendError(int sc) throws IOException {
        m_errorCode = sc;
        m_status = sc;
        m_committed = true;
    }

    @Override
    public void sendRedirect(String location) throws IOException {
        m_redirectUrl = location;
        m_status = 302;
        m_committed = true;
    }

    @Override
    public void setDateHeader(String name, long date) { m_headers.put(name, String.valueOf(date)); }

    @Override
    public void addDateHeader(String name, long date) { m_headers.put(name, String.valueOf(date)); }

    @Override
    public void setHeader(String name, String value) { m_headers.put(name, value); }

    @Override
    public void addHeader(String name, String value) { m_headers.put(name, value); }

    @Override
    public void setIntHeader(String name, int value) { m_headers.put(name, String.valueOf(value)); }

    @Override
    public void addIntHeader(String name, int value) { m_headers.put(name, String.valueOf(value)); }

    @Override
    public void setStatus(int sc) { m_status = sc; }

    @Override
    public void setStatus(int sc, String sm) { m_status = sc; }

    @Override
    public String getHeader(String name) { return m_headers.get(name); }

    @Override
    public Collection<String> getHeaders(String name) {
        String val = m_headers.get(name);
        return val != null ? Collections.singletonList(val) : Collections.emptyList();
    }

    @Override
    public Collection<String> getHeaderNames() { return m_headers.keySet(); }

    @Override
    public String getCharacterEncoding() { return "UTF-8"; }

    @Override
    public String getContentType() { return m_contentType; }

    @Override
    public ServletOutputStream getOutputStream() {
        return new ServletOutputStream() {
            @Override
            public boolean isReady() { return true; }

            @Override
            public void setWriteListener(WriteListener writeListener) {}

            @Override
            public void write(int b) { m_writer.write(b); }
        };
    }

    @Override
    public PrintWriter getWriter() { return new PrintWriter(m_writer); }

    @Override
    public void setCharacterEncoding(String charset) {}

    @Override
    public void setContentLength(int len) {}

    @Override
    public void setContentLengthLong(long len) {}

    @Override
    public void setContentType(String type) { m_contentType = type; }

    @Override
    public void setBufferSize(int size) {}

    @Override
    public int getBufferSize() { return 0; }

    @Override
    public void flushBuffer() {}

    @Override
    public void resetBuffer() {}

    @Override
    public boolean isCommitted() { return m_committed; }

    @Override
    public void reset() {
        m_status = 200;
        m_headers.clear();
        m_committed = false;
    }

    @Override
    public void setLocale(Locale loc) {}

    @Override
    public Locale getLocale() { return Locale.ENGLISH; }
}
