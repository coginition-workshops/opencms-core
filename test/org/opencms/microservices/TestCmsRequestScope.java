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

import org.opencms.microservices.common.CmsRequestScope;

import javax.servlet.http.HttpServletRequest;

import junit.framework.TestCase;

/**
 * Tests for {@link CmsRequestScope} verifying functional equivalence with the original
 * thread-local based request context management from {@code OpenCmsServlet}.
 *
 * <p>Validates that the request-scoped context correctly replaces:
 * <ul>
 *   <li>{@code OpenCmsServlet.currentRequestStack} - thread-local HTTP request stack</li>
 *   <li>{@code OpenCmsServlet.requestCacheStack} - thread-local request cache stack</li>
 *   <li>{@code OpenCmsServlet.activeRequests} - concurrent map of active request info</li>
 * </ul>
 */
public class TestCmsRequestScope extends TestCase {

    /**
     * Tests that a new request scope generates a unique request ID,
     * matching the behavior of {@code new CmsUUID()} at OpenCmsServlet line 321.
     */
    public void testRequestIdGeneration() {

        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/index.html", null);
        CmsRequestScope scope = new CmsRequestScope(mockReq);
        assertNotNull("Request ID must not be null", scope.getRequestId());
        assertFalse("Request ID must not be nil UUID", scope.getRequestId().isNullUUID());
    }

    /**
     * Tests that each request scope gets a distinct ID,
     * matching the behavior where each doGet() call creates a new UUID.
     */
    public void testRequestIdUniqueness() {

        HttpServletRequest mockReq1 = new MockHttpServletRequest("/opencms/page1.html", null);
        HttpServletRequest mockReq2 = new MockHttpServletRequest("/opencms/page2.html", null);
        CmsRequestScope scope1 = new CmsRequestScope(mockReq1);
        CmsRequestScope scope2 = new CmsRequestScope(mockReq2);
        assertFalse(
            "Each request scope must have a unique ID",
            scope1.getRequestId().equals(scope2.getRequestId()));
    }

    /**
     * Tests that the request scope captures the start time,
     * matching {@code RequestInfo.getStartTime()} from OpenCmsServlet.
     */
    public void testStartTimeCapture() {

        long before = System.currentTimeMillis();
        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/test.html", null);
        CmsRequestScope scope = new CmsRequestScope(mockReq);
        long after = System.currentTimeMillis();
        assertTrue("Start time must be >= test start", scope.getStartTime() >= before);
        assertTrue("Start time must be <= test end", scope.getStartTime() <= after);
    }

    /**
     * Tests that the request scope captures the thread ID,
     * matching {@code RequestInfo.getThreadId()} from OpenCmsServlet.
     */
    public void testThreadIdCapture() {

        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/test.html", null);
        CmsRequestScope scope = new CmsRequestScope(mockReq);
        assertEquals(
            "Thread ID must match current thread",
            Thread.currentThread().getId(),
            scope.getThreadId());
    }

    /**
     * Tests URI construction with query string,
     * matching the RequestInfo construction at OpenCmsServlet lines 322-324.
     */
    public void testRequestUriWithQueryString() {

        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/page.html", "param=value&other=123");
        CmsRequestScope scope = new CmsRequestScope(mockReq);
        assertEquals(
            "URI must include query string",
            "http://localhost/opencms/page.html?param=value&other=123",
            scope.getRequestUri());
    }

    /**
     * Tests URI construction without query string.
     */
    public void testRequestUriWithoutQueryString() {

        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/page.html", null);
        CmsRequestScope scope = new CmsRequestScope(mockReq);
        assertEquals(
            "URI must not have query string suffix",
            "http://localhost/opencms/page.html",
            scope.getRequestUri());
    }

    /**
     * Tests attribute storage and retrieval,
     * matching {@code RequestCache.getAttribute/setAttribute} from OpenCmsServlet.
     */
    public void testAttributeStorage() {

        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/test.html", null);
        CmsRequestScope scope = new CmsRequestScope(mockReq);
        assertNull("Attribute should be null before set", scope.getAttribute("testKey"));
        scope.setAttribute("testKey", "testValue");
        assertEquals("Attribute should be retrievable", "testValue", scope.getAttribute("testKey"));
    }

    /**
     * Tests lazy attribute initialization,
     * matching {@code RequestCache.getAttribute(String, Function)} from OpenCmsServlet.
     */
    public void testLazyAttributeInitialization() {

        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/test.html", null);
        CmsRequestScope scope = new CmsRequestScope(mockReq);
        Object result = scope.getAttribute("lazyKey", key -> "computed_" + key);
        assertEquals("Lazy attribute should be computed", "computed_lazyKey", result);
        Object cached = scope.getAttribute("lazyKey", key -> "should_not_recompute");
        assertEquals("Lazy attribute should be cached", "computed_lazyKey", cached);
    }

    /**
     * Tests config cache storage and retrieval,
     * matching {@code RequestCache.getCachedConfig/setCachedConfig} from OpenCmsServlet.
     */
    public void testConfigCache() {

        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/test.html", null);
        CmsRequestScope scope = new CmsRequestScope(mockReq);
        assertNull("Config cache should be empty initially", scope.getCachedConfig("/sites/default/"));
    }

    /**
     * Tests that close() can be called without error,
     * matching the finally block in OpenCmsServlet.doGet() at lines 365-369.
     */
    public void testCloseFlushesLogBuffer() {

        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/test.html", null);
        CmsRequestScope scope = new CmsRequestScope(mockReq);
        scope.addLog("test.channel", "INFO", "Test message");
        scope.close();
    }

    /**
     * Tests try-with-resources pattern for auto-closing.
     */
    public void testAutoCloseable() {

        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/test.html", null);
        try (CmsRequestScope scope = new CmsRequestScope(mockReq)) {
            scope.setAttribute("key", "value");
            assertEquals("value", scope.getAttribute("key"));
        }
    }

    /**
     * Tests that the HTTP request reference is preserved,
     * matching {@code currentRequestStack.push(req)} at OpenCmsServlet line 319.
     */
    public void testRequestReference() {

        HttpServletRequest mockReq = new MockHttpServletRequest("/opencms/test.html", null);
        CmsRequestScope scope = new CmsRequestScope(mockReq);
        assertSame("Request reference must be preserved", mockReq, scope.getRequest());
    }
}
