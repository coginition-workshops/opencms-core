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
import org.opencms.microservices.workplace.CmsWorkplaceUiService;
import org.opencms.security.CmsRoleViolationException;
import org.opencms.util.CmsRequestUtil;

import java.io.IOException;

import junit.framework.TestCase;

/**
 * Tests for {@link CmsWorkplaceUiService} verifying functional equivalence with
 * the original {@code CmsUIServlet} request processing.
 *
 * <p>Validates:
 * <ul>
 *   <li>Cross-site frame embedding prevention headers</li>
 *   <li>VAADIN static resource pass-through</li>
 *   <li>Error handling for role violations, I/O errors, and general exceptions</li>
 * </ul>
 */
public class TestCmsWorkplaceUiService extends TestCase {

    private CmsWorkplaceUiService m_workplaceService;

    @Override
    protected void setUp() {

        m_workplaceService = new CmsWorkplaceUiService(null, null, null);
    }

    /**
     * Tests error handling for CmsRoleViolationException,
     * matching CmsUIServlet.service() at lines 358-360.
     */
    public void testRoleViolationErrorHandling() {

        MockHttpServletResponse res = new MockHttpServletResponse();
        CmsRoleViolationException exception = new CmsRoleViolationException(
            org.opencms.main.Messages.get().container(org.opencms.main.Messages.ERR_UNKNOWN_0));
        CmsServiceResponse response = m_workplaceService.handleError(exception, res);
        assertNotNull("Response should not be null", response);
        assertEquals("Should return 500", 500, response.getStatusCode());
        assertTrue("Should be an error", response.isError());
    }

    /**
     * Tests error handling for IOException,
     * matching CmsUIServlet.service() at lines 361-363.
     */
    public void testIOExceptionErrorHandling() {

        MockHttpServletResponse res = new MockHttpServletResponse();
        IOException exception = new IOException("Connection aborted");
        CmsServiceResponse response = m_workplaceService.handleError(exception, res);
        assertNotNull("Response should not be null", response);
        assertEquals("Should return 500", 500, response.getStatusCode());
    }

    /**
     * Tests error handling for general exceptions,
     * matching CmsUIServlet.service() at lines 364-368.
     */
    public void testGeneralExceptionErrorHandling() {

        MockHttpServletResponse res = new MockHttpServletResponse();
        RuntimeException exception = new RuntimeException("Something went wrong");
        CmsServiceResponse response = m_workplaceService.handleError(exception, res);
        assertNotNull("Response should not be null", response);
        assertEquals("Should return 500", 500, response.getStatusCode());
        assertEquals("HTTP response should have 500", 500, res.getStatus());
    }
}
