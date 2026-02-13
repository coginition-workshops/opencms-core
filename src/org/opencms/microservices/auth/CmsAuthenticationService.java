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

package org.opencms.microservices.auth;

import org.opencms.db.CmsDefaultUsers;
import org.opencms.db.CmsSecurityManager;
import org.opencms.file.CmsObject;
import org.opencms.file.CmsProject;
import org.opencms.file.CmsRequestContext;
import org.opencms.file.CmsUser;
import org.opencms.main.CmsContextInfo;
import org.opencms.main.CmsException;
import org.opencms.main.CmsLog;
import org.opencms.main.I_CmsEventListener;
import org.opencms.main.Messages;
import org.opencms.main.OpenCms;
import org.opencms.security.CmsRole;
import org.opencms.security.CmsRoleViolationException;
import org.opencms.security.I_CmsAuthorizationHandler;
import org.opencms.security.I_CmsCredentialsResolver;
import org.opencms.site.CmsSiteManagerImpl;
import org.opencms.ui.login.CmsLoginHelper;
import org.opencms.workplace.CmsWorkplaceManager;
import org.opencms.workplace.CmsWorkplaceSettings;

import java.io.IOException;
import java.util.Collections;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * Authentication microservice that extracts and encapsulates user authentication logic
 * from the monolithic {@code OpenCmsCore}.
 *
 * <p>This service consolidates the authentication flow that was previously spread across:
 * <ul>
 *   <li>{@code OpenCmsCore.initCmsObject(HttpServletRequest, HttpServletResponse)} - session-based auth</li>
 *   <li>{@code OpenCmsCore.initCmsObject(HttpServletRequest, HttpServletResponse, boolean)} - privileged login</li>
 *   <li>{@code OpenCmsCore.initCmsObjectFromSession(HttpServletRequest)} - session restoration</li>
 *   <li>{@code CmsSecurityManager} - permission enforcement</li>
 *   <li>{@code I_CmsCredentialsResolver} - credential resolution</li>
 * </ul>
 *
 * <p>The authentication follows the same three-step cascade as the original implementation
 * (see {@code OpenCmsCore.initCmsObject()} at lines 1248-1335):
 * <ol>
 *   <li>Session authentication: restore CmsObject from HTTP session</li>
 *   <li>Authorization handler: delegate to configured {@code I_CmsAuthorizationHandler}</li>
 *   <li>Default user: fall back to Guest user with Online project</li>
 * </ol>
 *
 * @since 18.0
 */
public class CmsAuthenticationService {

    private static final Log LOG = CmsLog.getLog(CmsAuthenticationService.class);

    private final CmsSecurityManager m_securityManager;
    private final I_CmsAuthorizationHandler m_authorizationHandler;
    private final I_CmsCredentialsResolver m_credentialsResolver;
    private final CmsDefaultUsers m_defaultUsers;
    private final CmsSiteManagerImpl m_siteManager;
    private final java.util.function.Function<HttpServletRequest, CmsObject> m_sessionInitializer;
    private final java.util.function.BiFunction<HttpServletRequest, HttpServletResponse, String> m_loginFormUrlProvider;

    /**
     * Creates a new authentication service with the given dependencies.
     *
     * <p>These components were previously accessed as singleton fields within {@code OpenCmsCore}
     * (see lines 223-257 of OpenCmsCore.java).</p>
     *
     * @param securityManager the security manager for permission checks and user reads
     * @param authorizationHandler the configured authorization handler
     * @param credentialsResolver the credentials resolver
     * @param defaultUsers the default user names configuration
     * @param siteManager the site manager for request-to-site matching
     */
    public CmsAuthenticationService(
        CmsSecurityManager securityManager,
        I_CmsAuthorizationHandler authorizationHandler,
        I_CmsCredentialsResolver credentialsResolver,
        CmsDefaultUsers defaultUsers,
        CmsSiteManagerImpl siteManager,
        java.util.function.Function<HttpServletRequest, CmsObject> sessionInitializer,
        java.util.function.BiFunction<HttpServletRequest, HttpServletResponse, String> loginFormUrlProvider) {

        m_securityManager = securityManager;
        m_authorizationHandler = authorizationHandler;
        m_credentialsResolver = credentialsResolver;
        m_defaultUsers = defaultUsers;
        m_siteManager = siteManager;
        m_sessionInitializer = sessionInitializer;
        m_loginFormUrlProvider = loginFormUrlProvider;
    }

    /**
     * Initializes a CmsObject for the current request, following the same cascade as the original
     * {@code OpenCmsCore.initCmsObject(HttpServletRequest, HttpServletResponse)} at lines 1248-1335.
     *
     * <p>The authentication cascade is:
     * <ol>
     *   <li>Try to restore from session via {@link #initCmsObjectFromSession(HttpServletRequest)}</li>
     *   <li>Try authorization handler via {@code I_CmsAuthorizationHandler.initCmsObject()}</li>
     *   <li>Fall back to Guest user with Online project</li>
     * </ol>
     *
     * @param req the current HTTP request
     * @param res the current HTTP response
     * @return the initialized CmsObject
     * @throws IOException if authorization request fails
     * @throws CmsException if initialization fails
     */
    public CmsObject initCmsObject(HttpServletRequest req, HttpServletResponse res)
    throws IOException, CmsException {

        return initCmsObject(req, res, true);
    }

    /**
     * Initializes a CmsObject with optional privileged login support.
     *
     * <p>Mirrors {@code OpenCmsCore.initCmsObject(HttpServletRequest, HttpServletResponse, boolean)}
     * at lines 1248-1335. When {@code allowPrivilegedLogin} is true, the authorization handler
     * is consulted if session authentication fails.</p>
     *
     * @param req the current HTTP request
     * @param res the current HTTP response
     * @param allowPrivilegedLogin whether to allow login through authorization handlers
     * @return the initialized CmsObject
     * @throws IOException if authorization request fails
     * @throws CmsException if initialization fails
     */
    public CmsObject initCmsObject(HttpServletRequest req, HttpServletResponse res, boolean allowPrivilegedLogin)
    throws IOException, CmsException {

        CmsObject cms = initCmsObjectFromSession(req);
        if (cms != null) {
            return cms;
        }
        if (allowPrivilegedLogin) {
            I_CmsAuthorizationHandler.I_PrivilegedLoginAction loginAction = createPrivilegedLoginAction(req);
            try {
                CmsObject adminCms = OpenCms.initCmsObject(m_defaultUsers.getUserAdmin());
                loginAction.setCmsObject(adminCms);
            } catch (CmsException e) {
                LOG.error(e.getLocalizedMessage(), e);
            }
            cms = m_authorizationHandler.initCmsObject(req, loginAction);
            if (cms != null) {
                return cms;
            }
            String loginFormUrl = m_loginFormUrlProvider.apply(req, res);
            m_authorizationHandler.requestAuthorization(req, res, loginFormUrl);
        }
        try {
            cms = OpenCms.initCmsObject(m_defaultUsers.getUserGuest());
            cms.getRequestContext().setSiteRoot(m_siteManager.matchRequest(req).getSiteRoot());
            cms.getRequestContext().setCurrentProject(cms.readProject(CmsProject.ONLINE_PROJECT_ID));
        } catch (CmsException e) {
            LOG.error(e.getLocalizedMessage(), e);
        }
        return cms;
    }

    /**
     * Attempts to restore a CmsObject from the HTTP session.
     *
     * <p>Mirrors {@code OpenCmsCore.initCmsObjectFromSession(HttpServletRequest)}
     * at lines 1373-1417. Returns null if no valid session is found.</p>
     *
     * @param req the current HTTP request
     * @return the restored CmsObject, or {@code null} if no session exists
     */
    public CmsObject initCmsObjectFromSession(HttpServletRequest req) {

        return m_sessionInitializer.apply(req);
    }

    /**
     * Validates that the current user has the required role.
     *
     * <p>Wraps {@code CmsSecurityManager.checkRole()} for microservice use.</p>
     *
     * @param cms the current CmsObject
     * @param role the required role
     * @throws CmsRoleViolationException if the user doesn't have the required role
     */
    public void checkRole(CmsObject cms, CmsRole role) throws CmsRoleViolationException {

        OpenCms.getRoleManager().checkRole(cms, role);
    }

    /**
     * Checks whether the current user has the specified role.
     *
     * @param cms the current CmsObject
     * @param role the role to check
     * @return {@code true} if the user has the role
     */
    public boolean hasRole(CmsObject cms, CmsRole role) {

        return OpenCms.getRoleManager().hasRole(cms, role);
    }

    /**
     * Returns the configured authorization handler.
     *
     * @return the authorization handler
     */
    public I_CmsAuthorizationHandler getAuthorizationHandler() {

        return m_authorizationHandler;
    }

    /**
     * Returns the configured credentials resolver.
     *
     * @return the credentials resolver
     */
    public I_CmsCredentialsResolver getCredentialsResolver() {

        return m_credentialsResolver;
    }

    /**
     * Returns the default users configuration.
     *
     * @return the default users
     */
    public CmsDefaultUsers getDefaultUsers() {

        return m_defaultUsers;
    }

    /**
     * Creates a privileged login action for use with the authorization handler.
     *
     * <p>Mirrors the anonymous inner class created in {@code OpenCmsCore.initCmsObject()}
     * at lines 1258-1317, which handles the complete privileged login flow including
     * workplace settings initialization and login event firing.</p>
     *
     * @param req the current HTTP request
     * @return the privileged login action
     */
    private I_CmsAuthorizationHandler.I_PrivilegedLoginAction createPrivilegedLoginAction(HttpServletRequest req) {

        return new I_CmsAuthorizationHandler.I_PrivilegedLoginAction() {

            private CmsObject m_adminCms;

            @Override
            public CmsObject doLogin(HttpServletRequest request, String principal) throws CmsException {

                try {
                    CmsUser user = m_adminCms.readUser(principal);
                    if (!user.isEnabled()) {
                        throw new CmsException(
                            Messages.get().container(Messages.ERR_INVALID_INIT_USER_2, user.getName(), "-"));
                    }
                    CmsContextInfo contextInfo = new CmsContextInfo(m_adminCms.getRequestContext());
                    contextInfo.setUserName(principal);
                    CmsObject newCms = OpenCms.initCmsObject(m_adminCms, contextInfo);
                    if ((contextInfo.getRequestedUri().startsWith("/system/workplace/")
                        || request.getRequestURI().startsWith(OpenCms.getSystemInfo().getWorkplaceContext()))
                        && OpenCms.getRoleManager().hasRole(newCms, CmsRole.ELEMENT_AUTHOR)) {
                        LOG.debug("Handling workplace login for user " + principal);
                        CmsWorkplaceSettings settings = CmsLoginHelper.initSiteAndProject(newCms);
                        request.getSession(true).setAttribute(
                            CmsWorkplaceManager.SESSION_WORKPLACE_SETTINGS,
                            settings);
                        OpenCms.getSessionManager().updateSessionInfo(newCms, request);
                    }
                    m_adminCms.updateLastLoginDate(user);
                    OpenCms.fireCmsEvent(
                        I_CmsEventListener.EVENT_LOGIN_USER,
                        Collections.<String, Object> singletonMap("data", user));
                    return newCms;
                } finally {
                    m_adminCms = null;
                }
            }

            @Override
            public CmsObject getCmsObject() {

                return m_adminCms;
            }

            @Override
            public void setCmsObject(CmsObject adminCms) {

                m_adminCms = adminCms;
            }
        };
    }
}
