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

import org.opencms.microservices.common.CmsServiceResponse;

import junit.framework.TestCase;

/**
 * Tests for {@link CmsServiceResponse} verifying that all HTTP response types
 * used in the original servlet code are correctly represented.
 */
public class TestCmsServiceResponse extends TestCase {

    /**
     * Tests that OK response has status 200 and no redirect/error.
     */
    public void testOkResponse() {

        CmsServiceResponse response = CmsServiceResponse.OK;
        assertEquals(200, response.getStatusCode());
        assertTrue(response.isSuccess());
        assertFalse(response.isRedirect());
        assertFalse(response.isError());
        assertNull(response.getRedirectUrl());
        assertNull(response.getErrorMessage());
    }

    /**
     * Tests temporary redirect (302) matching {@code res.sendRedirect()} calls
     * in the original servlets.
     */
    public void testTemporaryRedirect() {

        CmsServiceResponse response = CmsServiceResponse.redirect("http://example.com/target");
        assertEquals(302, response.getStatusCode());
        assertTrue(response.isRedirect());
        assertFalse(response.isError());
        assertFalse(response.isSuccess());
        assertEquals("http://example.com/target", response.getRedirectUrl());
    }

    /**
     * Tests permanent redirect (301) matching {@code SC_MOVED_PERMANENTLY} handling
     * in {@code OpenCmsCore.showResource()} at lines 2307-2311.
     */
    public void testPermanentRedirect() {

        CmsServiceResponse response = CmsServiceResponse.permanentRedirect("http://example.com/permanent");
        assertEquals(301, response.getStatusCode());
        assertTrue(response.isRedirect());
        assertEquals("http://example.com/permanent", response.getRedirectUrl());
    }

    /**
     * Tests forbidden response (403) matching {@code res.sendError(SC_FORBIDDEN)}
     * at OpenCmsServlet.doGet() line 342.
     */
    public void testForbiddenResponse() {

        CmsServiceResponse response = CmsServiceResponse.forbidden();
        assertEquals(403, response.getStatusCode());
        assertTrue(response.isError());
        assertFalse(response.isSuccess());
        assertFalse(response.isRedirect());
    }

    /**
     * Tests unauthorized response (401) matching the handling in
     * {@code OpenCmsCore.invokeGwtService()} at lines 2220-2227.
     */
    public void testUnauthorizedResponse() {

        CmsServiceResponse response = CmsServiceResponse.unauthorized("Role violation");
        assertEquals(401, response.getStatusCode());
        assertTrue(response.isError());
        assertEquals("Role violation", response.getErrorMessage());
    }

    /**
     * Tests internal server error response (500) matching the handling in
     * {@code OpenCmsCore.invokeGwtService()} at lines 2231-2238.
     */
    public void testInternalServerError() {

        CmsServiceResponse response = CmsServiceResponse.internalError("Something went wrong");
        assertEquals(500, response.getStatusCode());
        assertTrue(response.isError());
        assertEquals("Something went wrong", response.getErrorMessage());
    }

    /**
     * Tests custom error response with arbitrary status code.
     */
    public void testCustomError() {

        CmsServiceResponse response = CmsServiceResponse.error(404, "Not Found");
        assertEquals(404, response.getStatusCode());
        assertTrue(response.isError());
        assertEquals("Not Found", response.getErrorMessage());
    }

    /**
     * Tests header chaining matching {@code res.setHeader()} calls in the original servlets,
     * e.g., server version header at OpenCmsServlet.doGet() line 332.
     */
    public void testHeaderChaining() {

        CmsServiceResponse response = new CmsServiceResponse(200, null, null)
            .withHeader("Server", "OpenCms/18.0")
            .withHeader("X-Custom", "value");
        assertEquals("OpenCms/18.0", response.getHeaders().get("Server"));
        assertEquals("value", response.getHeaders().get("X-Custom"));
        assertEquals(2, response.getHeaders().size());
    }

    /**
     * Tests that headers map is unmodifiable.
     */
    public void testHeadersUnmodifiable() {

        CmsServiceResponse response = new CmsServiceResponse(200, null, null);
        try {
            response.getHeaders().put("illegal", "modification");
            fail("Headers map should be unmodifiable");
        } catch (UnsupportedOperationException e) {
            // expected
        }
    }

    /**
     * Tests status code boundary classification.
     */
    public void testStatusCodeClassification() {

        assertTrue(new CmsServiceResponse(200, null, null).isSuccess());
        assertTrue(new CmsServiceResponse(201, null, null).isSuccess());
        assertTrue(new CmsServiceResponse(299, null, null).isSuccess());
        assertFalse(new CmsServiceResponse(300, null, null).isSuccess());
        assertFalse(new CmsServiceResponse(300, null, null).isError());
        assertTrue(new CmsServiceResponse(400, null, null).isError());
        assertTrue(new CmsServiceResponse(500, null, null).isError());
        assertTrue(new CmsServiceResponse(301, "url", null).isRedirect());
        assertFalse(new CmsServiceResponse(200, null, null).isRedirect());
    }
}
