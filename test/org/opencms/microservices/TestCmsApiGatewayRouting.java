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

import org.opencms.microservices.gateway.CmsApiGateway;
import org.opencms.microservices.gateway.CmsApiGateway.ServiceTarget;

import junit.framework.TestCase;

/**
 * Tests for {@link CmsApiGateway} request routing, verifying functional equivalence
 * with the original URL pattern routing in {@code OpenCmsServlet.doGet()} and {@code web.xml}.
 *
 * <p>These tests validate that:
 * <ul>
 *   <li>All URL patterns from web.xml map to the correct microservice</li>
 *   <li>The path-based routing within /opencms/* matches the original doGet() logic</li>
 *   <li>Edge cases in URL matching are handled identically</li>
 * </ul>
 */
public class TestCmsApiGatewayRouting extends TestCase {

    private CmsApiGateway m_gateway;

    @Override
    protected void setUp() {

        m_gateway = new CmsApiGateway(null, null, null, null, null, null);
    }

    /**
     * Tests built-in service path routing.
     * Matches OpenCmsServlet.doGet() line 348: path.startsWith(HANDLE_BUILTIN_SERVICE)
     */
    public void testBuiltinServiceRouting() {

        assertEquals(
            "Built-in service path must route to BUILTIN_SERVICE",
            ServiceTarget.BUILTIN_SERVICE,
            m_gateway.resolveServiceTarget("/handleBuiltinService/unlockPage"));

        assertEquals(
            "Session update must route to BUILTIN_SERVICE",
            ServiceTarget.BUILTIN_SERVICE,
            m_gateway.resolveServiceTarget("/handleBuiltinService/updateSession"));

        assertEquals(
            "File unlock must route to BUILTIN_SERVICE",
            ServiceTarget.BUILTIN_SERVICE,
            m_gateway.resolveServiceTarget("/handleBuiltinService/unlockFile/abc-123"));
    }

    /**
     * Tests request handler path routing.
     * Matches OpenCmsServlet.doGet() line 353: path.startsWith(HANDLE_PATH)
     */
    public void testRequestHandlerRouting() {

        assertEquals(
            "Handler path must route to REQUEST_HANDLER",
            ServiceTarget.REQUEST_HANDLER,
            m_gateway.resolveServiceTarget("/handle/myHandler"));

        assertEquals(
            "Nested handler path must route to REQUEST_HANDLER",
            ServiceTarget.REQUEST_HANDLER,
            m_gateway.resolveServiceTarget("/handle/foo/bar/baz"));
    }

    /**
     * Tests GWT RPC path routing.
     * Matches OpenCmsServlet.doGet() line 356: path.endsWith(HANDLE_GWT)
     */
    public void testGwtRpcRouting() {

        assertEquals(
            "GWT service path must route to GWT_RPC",
            ServiceTarget.GWT_RPC,
            m_gateway.resolveServiceTarget("/org.opencms.ade.containerpage.CmsContainerpageService.gwt"));

        assertEquals(
            "Content service GWT path must route to GWT_RPC",
            ServiceTarget.GWT_RPC,
            m_gateway.resolveServiceTarget("/org.opencms.ade.contenteditor.CmsContentService.gwt"));

        assertEquals(
            "Sitemap service GWT path must route to GWT_RPC",
            ServiceTarget.GWT_RPC,
            m_gateway.resolveServiceTarget("/org.opencms.ade.sitemap.CmsVfsSitemapService.gwt"));
    }

    /**
     * Tests VFS resource path routing (default case).
     * Matches OpenCmsServlet.doGet() line 363: else clause (all other paths)
     */
    public void testContentDeliveryRouting() {

        assertEquals(
            "Normal page path must route to CONTENT_DELIVERY",
            ServiceTarget.CONTENT_DELIVERY,
            m_gateway.resolveServiceTarget("/index.html"));

        assertEquals(
            "Nested resource path must route to CONTENT_DELIVERY",
            ServiceTarget.CONTENT_DELIVERY,
            m_gateway.resolveServiceTarget("/sites/default/en/about.html"));

        assertEquals(
            "Root path must route to CONTENT_DELIVERY",
            ServiceTarget.CONTENT_DELIVERY,
            m_gateway.resolveServiceTarget("/"));

        assertEquals(
            "Image resource must route to CONTENT_DELIVERY",
            ServiceTarget.CONTENT_DELIVERY,
            m_gateway.resolveServiceTarget("/system/modules/com.example/resources/image.png"));
    }

    /**
     * Tests full URI routing matching web.xml servlet mappings.
     */
    public void testFullUriRoutingOpenCms() {

        assertEquals(
            "/opencms/index.html must route to CONTENT_DELIVERY",
            ServiceTarget.CONTENT_DELIVERY,
            m_gateway.resolveServiceTargetFromUri("/opencms/index.html"));

        assertEquals(
            "/opencms/handleBuiltinService/unlockPage must route to BUILTIN_SERVICE",
            ServiceTarget.BUILTIN_SERVICE,
            m_gateway.resolveServiceTargetFromUri("/opencms/handleBuiltinService/unlockPage"));

        assertEquals(
            "/opencms/handle/foo must route to REQUEST_HANDLER",
            ServiceTarget.REQUEST_HANDLER,
            m_gateway.resolveServiceTargetFromUri("/opencms/handle/foo"));

        assertEquals(
            "/opencms/SomeService.gwt must route to GWT_RPC",
            ServiceTarget.GWT_RPC,
            m_gateway.resolveServiceTargetFromUri("/opencms/SomeService.gwt"));
    }

    /**
     * Tests workplace UI routing matching web.xml servlet mappings.
     */
    public void testFullUriRoutingWorkplace() {

        assertEquals(
            "/workplace/ must route to WORKPLACE_UI",
            ServiceTarget.WORKPLACE_UI,
            m_gateway.resolveServiceTargetFromUri("/workplace/"));

        assertEquals(
            "/workplace/app must route to WORKPLACE_UI",
            ServiceTarget.WORKPLACE_UI,
            m_gateway.resolveServiceTargetFromUri("/workplace/app"));

        assertEquals(
            "/VAADIN/themes/opencms/styles.css must route to WORKPLACE_UI",
            ServiceTarget.WORKPLACE_UI,
            m_gateway.resolveServiceTargetFromUri("/VAADIN/themes/opencms/styles.css"));

        assertEquals(
            "/workplace/sitemap/editor must route to WORKPLACE_UI",
            ServiceTarget.WORKPLACE_UI,
            m_gateway.resolveServiceTargetFromUri("/workplace/sitemap/editor"));

        assertEquals(
            "/workplace/dialogs/edit must route to WORKPLACE_UI",
            ServiceTarget.WORKPLACE_UI,
            m_gateway.resolveServiceTargetFromUri("/workplace/dialogs/edit"));
    }

    /**
     * Tests error handler routing matching web.xml servlet mappings.
     */
    public void testFullUriRoutingErrorHandler() {

        assertEquals(
            "/opencms-errorhandler/handle404 must route to ERROR_HANDLER",
            ServiceTarget.ERROR_HANDLER,
            m_gateway.resolveServiceTargetFromUri("/opencms-errorhandler/handle404"));

        assertEquals(
            "/opencms-errorhandler/handle500 must route to ERROR_HANDLER",
            ServiceTarget.ERROR_HANDLER,
            m_gateway.resolveServiceTargetFromUri("/opencms-errorhandler/handle500"));

        assertEquals(
            "/workplace/errorpage/ must route to ERROR_HANDLER",
            ServiceTarget.ERROR_HANDLER,
            m_gateway.resolveServiceTargetFromUri("/workplace/errorpage/"));
    }

    /**
     * Tests setup and update wizard routing matching web.xml servlet mappings.
     */
    public void testFullUriRoutingSetupUpdate() {

        assertEquals(
            "/setup/ must route to SETUP",
            ServiceTarget.SETUP,
            m_gateway.resolveServiceTargetFromUri("/setup/"));

        assertEquals(
            "/update/ must route to UPDATE",
            ServiceTarget.UPDATE,
            m_gateway.resolveServiceTargetFromUri("/update/"));
    }

    /**
     * Tests that .gwt suffix is only matched at the end of the path,
     * not in the middle (e.g., /some.gwt.path should not match GWT_RPC).
     */
    public void testGwtSuffixOnlyAtEnd() {

        assertEquals(
            "Path ending with .gwt must route to GWT_RPC",
            ServiceTarget.GWT_RPC,
            m_gateway.resolveServiceTarget("/service.gwt"));

        assertEquals(
            "Path with .gwt in middle must NOT route to GWT_RPC",
            ServiceTarget.CONTENT_DELIVERY,
            m_gateway.resolveServiceTarget("/some.gwt.path"));
    }

    /**
     * Tests routing priority: builtin service takes precedence over handler path.
     * The original doGet() checks HANDLE_BUILTIN_SERVICE before HANDLE_PATH.
     */
    public void testRoutingPriority() {

        assertEquals(
            "handleBuiltinService must take priority",
            ServiceTarget.BUILTIN_SERVICE,
            m_gateway.resolveServiceTarget("/handleBuiltinService/handle/foo"));
    }
}
