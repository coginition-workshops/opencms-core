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

package org.opencms.microservices.builtin;

import org.opencms.ade.containerpage.CmsContainerpageService;
import org.opencms.file.CmsObject;
import org.opencms.file.CmsResourceFilter;
import org.opencms.gwt.shared.CmsGwtConstants;
import org.opencms.main.CmsLog;
import org.opencms.main.OpenCms;
import org.opencms.microservices.auth.CmsAuthenticationService;
import org.opencms.util.CmsUUID;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * Built-in service handler microservice that extracts the small AJAX-related functionality
 * from the monolithic servlet.
 *
 * <p>This service migrates {@code OpenCmsCore.invokeBuiltinService()} (lines 2141-2164).
 * Built-in services are lightweight AJAX endpoints in the core that don't need to be
 * configurable. They handle:
 * <ul>
 *   <li>{@code /handleBuiltinService/unlockPage} - Unlock the current container page</li>
 *   <li>{@code /handleBuiltinService/updateSession} - Update session info (heartbeat)</li>
 *   <li>{@code /handleBuiltinService/unlockFile/<uuid>} - Unlock a specific resource by UUID</li>
 * </ul>
 *
 * <p>All built-in service paths are defined in {@code CmsGwtConstants}:
 * <ul>
 *   <li>{@code CmsGwtConstants.HANDLER_UNLOCK_PAGE}</li>
 *   <li>{@code CmsGwtConstants.HANDLER_UPDATE_SESSION}</li>
 *   <li>{@code CmsGwtConstants.UNLOCK_FILE_PREFIX}</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsBuiltinServiceHandler {

    private static final Log LOG = CmsLog.getLog(CmsBuiltinServiceHandler.class);

    private final CmsAuthenticationService m_authService;

    /**
     * Creates a new built-in service handler.
     *
     * @param authService the authentication service for CmsObject initialization
     */
    public CmsBuiltinServiceHandler(CmsAuthenticationService authService) {

        m_authService = authService;
    }

    /**
     * Handles a built-in service request.
     *
     * <p>This is a direct migration of {@code OpenCmsCore.invokeBuiltinService()} (lines 2141-2164).
     * The {@code remainingPath} parameter is the path after {@code /handleBuiltinService/},
     * with a leading slash preserved (the original code strips the prefix but keeps the slash
     * at line 351 of OpenCmsServlet).</p>
     *
     * <p>Service routing:
     * <ul>
     *   <li>{@code /unlockPage} → {@code CmsContainerpageService.unlockPage()}</li>
     *   <li>{@code /updateSession} → {@code OpenCms.getSessionManager().updateSessionInfo()} with heartbeat=true</li>
     *   <li>{@code /unlockFile/<uuid>} → {@code cms.unlockResource()} for the given UUID</li>
     * </ul></p>
     *
     * @param remainingPath the path remainder after the builtin service prefix
     * @param req the current HTTP request
     * @param res the current HTTP response
     * @throws ServletException if processing fails
     */
    public void handleBuiltinService(String remainingPath, HttpServletRequest req, HttpServletResponse res)
    throws ServletException {

        try {
            CmsObject cms = m_authService.initCmsObject(req, res);
            if (CmsGwtConstants.HANDLER_UNLOCK_PAGE.equals(remainingPath)) {
                CmsContainerpageService.unlockPage(cms, req, res);
            } else if (CmsGwtConstants.HANDLER_UPDATE_SESSION.equals(remainingPath)) {
                boolean isHeartbeatRequest = true;
                OpenCms.getSessionManager().updateSessionInfo(cms, req, isHeartbeatRequest);
            } else if (remainingPath.startsWith(CmsGwtConstants.UNLOCK_FILE_PREFIX)) {
                String idStr = remainingPath.substring(CmsGwtConstants.UNLOCK_FILE_PREFIX.length());
                try {
                    cms.unlockResource(cms.readResource(new CmsUUID(idStr), CmsResourceFilter.ALL));
                } catch (Exception e) {
                    LOG.debug(e.getLocalizedMessage(), e);
                }
            }
        } catch (Exception e) {
            LOG.error(e.getLocalizedMessage(), e);
            throw new ServletException(e);
        }
    }

    /**
     * Checks whether the given path matches a known built-in service.
     *
     * @param remainingPath the path to check
     * @return {@code true} if the path matches a known built-in service
     */
    public boolean isKnownService(String remainingPath) {

        return CmsGwtConstants.HANDLER_UNLOCK_PAGE.equals(remainingPath)
            || CmsGwtConstants.HANDLER_UPDATE_SESSION.equals(remainingPath)
            || remainingPath.startsWith(CmsGwtConstants.UNLOCK_FILE_PREFIX);
    }
}
