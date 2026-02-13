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

import org.opencms.jsp.util.CmsJspStatusBean;
import org.opencms.microservices.common.CmsServiceResponse;
import org.opencms.microservices.error.CmsErrorHandlingService;

import javax.servlet.http.HttpServletResponse;

import junit.framework.TestCase;

/**
 * Tests for {@link CmsErrorHandlingService} verifying functional equivalence with
 * the original {@code OpenCmsServletErrorHandler}.
 *
 * <p>Validates:
 * <ul>
 *   <li>Error status code propagation from request attributes</li>
 *   <li>HTTP method filtering (GET/HEAD/POST vs. others)</li>
 *   <li>VFS error handler path construction</li>
 *   <li>Missing status code returns 403 (matches original line 99)</li>
 * </ul>
 */
public class TestCmsErrorHandlingService extends TestCase {

    private CmsErrorHandlingService m_errorService;

    @Override
    protected void setUp() {

        m_errorService = new CmsErrorHandlingService();
    }

    /**
     * Tests that default HTTP methods (GET, HEAD, POST) receive full error handling,
     * matching OpenCmsServletErrorHandler.service() at lines 123-124.
     */
    public void testDefaultMethods() {

        assertTrue("GET should be a default method", m_errorService.isDefaultMethod("GET"));
        assertTrue("HEAD should be a default method", m_errorService.isDefaultMethod("HEAD"));
        assertTrue("POST should be a default method", m_errorService.isDefaultMethod("POST"));
    }

    /**
     * Tests that non-default HTTP methods are not processed with full error handling,
     * matching OpenCmsServletErrorHandler.service() at lines 125-130.
     */
    public void testNonDefaultMethods() {

        assertFalse("PUT should not be a default method", m_errorService.isDefaultMethod("PUT"));
        assertFalse("DELETE should not be a default method", m_errorService.isDefaultMethod("DELETE"));
        assertFalse("PROPFIND should not be a default method", m_errorService.isDefaultMethod("PROPFIND"));
        assertFalse("OPTIONS should not be a default method", m_errorService.isDefaultMethod("OPTIONS"));
        assertFalse("PATCH should not be a default method", m_errorService.isDefaultMethod("PATCH"));
    }

    /**
     * Tests that a request without error status code returns 403 Forbidden,
     * matching OpenCmsServletErrorHandler.doGet() at lines 97-100.
     */
    public void testNoStatusCodeReturnsForbidden() throws Exception {

        MockHttpServletRequest req = new MockHttpServletRequest("/opencms-errorhandler/handle404", null);
        MockHttpServletResponse res = new MockHttpServletResponse();
        CmsServiceResponse response = m_errorService.handleError(req, res);
        assertNotNull("Response should not be null", response);
        assertEquals("Should return 403", 403, response.getStatusCode());
        assertTrue("Should be an error response", response.isError());
        assertEquals("HTTP response should have 403", HttpServletResponse.SC_FORBIDDEN, res.getErrorCode());
    }

    /**
     * Tests non-default method error handling with status code,
     * matching OpenCmsServletErrorHandler.service() at lines 126-129.
     */
    public void testNonDefaultMethodWithStatusCode() {

        MockHttpServletRequest req = new MockHttpServletRequest("/opencms-errorhandler/handle404", null, "PROPFIND");
        req.setAttribute(CmsJspStatusBean.ERROR_STATUS_CODE, Integer.valueOf(404));
        MockHttpServletResponse res = new MockHttpServletResponse();
        CmsServiceResponse response = m_errorService.handleNonDefaultMethodError(req, res);
        assertNotNull("Response should not be null", response);
        assertEquals("Should return 404", 404, response.getStatusCode());
        assertEquals("HTTP response should have 404", 404, res.getStatus());
    }

    /**
     * Tests non-default method error handling without status code.
     */
    public void testNonDefaultMethodWithoutStatusCode() {

        MockHttpServletRequest req = new MockHttpServletRequest("/opencms-errorhandler/handle404", null, "PROPFIND");
        MockHttpServletResponse res = new MockHttpServletResponse();
        CmsServiceResponse response = m_errorService.handleNonDefaultMethodError(req, res);
        assertNotNull("Response should not be null", response);
        assertEquals("Should return 200 (OK)", 200, response.getStatusCode());
    }

    /**
     * Tests VFS error handler path construction,
     * matching the path format used in OpenCmsServlet.openErrorHandler().
     */
    public void testErrorHandlerVfsPath() {

        assertEquals(
            "404 handler path",
            "/system/handler/handle404.html",
            m_errorService.getErrorHandlerVfsPath(404));

        assertEquals(
            "500 handler path",
            "/system/handler/handle500.html",
            m_errorService.getErrorHandlerVfsPath(500));

        assertEquals(
            "403 handler path",
            "/system/handler/handle403.html",
            m_errorService.getErrorHandlerVfsPath(403));
    }
}
