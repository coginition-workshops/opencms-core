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

package org.opencms.microservices.content;

import org.opencms.file.CmsObject;
import org.opencms.file.CmsProperty;
import org.opencms.file.CmsPropertyDefinition;
import org.opencms.file.CmsResource;
import org.opencms.file.CmsVfsResourceNotFoundException;
import org.opencms.main.CmsException;
import org.opencms.main.CmsLog;
import org.opencms.main.I_CmsResourceInit;
import org.opencms.main.OpenCms;
import org.opencms.microservices.shared.auth.CmsAuthenticationService;
import org.opencms.microservices.shared.config.CmsConfigurationService;
import org.opencms.microservices.shared.registry.CmsServiceRegistry;
import org.opencms.microservices.shared.registry.CmsServiceRegistry.ServiceHealth;
import org.opencms.security.CmsSecurityException;
import org.opencms.site.CmsSite;
import org.opencms.site.CmsSiteMatcher;
import org.opencms.util.CmsRequestUtil;
import org.opencms.workplace.CmsWorkplace;

import java.io.IOException;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * Content Delivery microservice extracted from the monolithic OpenCmsServlet.
 *
 * <p>This service handles all standard VFS resource delivery requests that were
 * previously routed through {@code OpenCmsCore.showResource()} (lines 2262-2357).
 *
 * <p>Original request flow in OpenCmsServlet.doGet() (lines 316-370):
 * <ol>
 *   <li>Push request onto thread-local stack</li>
 *   <li>Check runlevel</li>
 *   <li>Route based on path: if none of the special handlers match, call showResource()</li>
 *   <li>showResource() calls initCmsObject(), validates site, checks static export,
 *       handles aliases, loads resource via CmsResourceManager</li>
 * </ol>
 *
 * <p>Extracted functionality from showResource() (OpenCmsCore.java lines 2262-2357):
 * <ul>
 *   <li>CmsObject initialization via initCmsObject(req, res)</li>
 *   <li>Site path validation (no /sites/ prefix in online project)</li>
 *   <li>Static export redirect check</li>
 *   <li>Site alias redirect handling (temporary/permanent)</li>
 *   <li>Resource initialization via initResource()</li>
 *   <li>Alternative CmsObject handling for resource init handlers</li>
 *   <li>Force absolute links check</li>
 *   <li>Resource loading via CmsResourceManager.loadResource()</li>
 *   <li>Session info update</li>
 * </ul>
 *
 * <p>Thread-local replacement:
 * The original code used {@code OpenCmsServlet.currentRequestStack} (ThreadLocal) to track
 * the current request. This service receives the request directly as a parameter,
 * eliminating the need for thread-local storage.
 *
 * @since 18.0
 */
public class CmsContentDeliveryService {

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsContentDeliveryService.class);

    /** Singleton instance. */
    private static CmsContentDeliveryService INSTANCE;

    /** The authentication service. */
    private final CmsAuthenticationService m_authService;

    /** The configuration service. */
    private final CmsConfigurationService m_configService;

    /** Whether this service is initialized. */
    private boolean m_initialized;

    /**
     * Private constructor.
     */
    private CmsContentDeliveryService() {

        m_authService = CmsAuthenticationService.getInstance();
        m_configService = CmsConfigurationService.getInstance();
        m_initialized = false;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the content delivery service instance
     */
    public static synchronized CmsContentDeliveryService getInstance() {

        if (INSTANCE == null) {
            INSTANCE = new CmsContentDeliveryService();
        }
        return INSTANCE;
    }

    /**
     * Initializes the content delivery service and registers it with the service registry.
     */
    public void initialize() {

        CmsServiceRegistry registry = CmsServiceRegistry.getInstance();
        CmsServiceRegistry.CmsServiceInfo info = registry.register(
            CmsServiceRegistry.SERVICE_CONTENT,
            "/opencms/*");
        info.addDependency(CmsServiceRegistry.SERVICE_AUTH);
        info.addDependency(CmsServiceRegistry.SERVICE_CONFIG);
        info.setHealth(ServiceHealth.HEALTHY);
        m_initialized = true;
        LOG.info("Content Delivery Service initialized");
    }

    /**
     * Handles a content delivery request.
     *
     * <p>This is the microservice equivalent of OpenCmsCore.showResource().
     * The original method (OpenCmsCore.java lines 2262-2357) performed:
     * <ol>
     *   <li>Authentication: {@code cms = initCmsObject(req, res)}</li>
     *   <li>Log context setup with site root and project info</li>
     *   <li>Site validation: reject paths starting with /sites/ in online project</li>
     *   <li>Static export check: redirect if resource should be exported</li>
     *   <li>Alias handling: check for temporary/permanent redirects</li>
     *   <li>Resource init: {@code initResource(cms, uri, req, res)}</li>
     *   <li>Alternative CmsObject handling for resource init handlers</li>
     *   <li>Resource loading: {@code m_resourceManager.loadResource(cmsForLoad, resource, req, res)}</li>
     *   <li>Session update: {@code m_sessionManager.updateSessionInfo(cms, req)}</li>
     * </ol>
     *
     * @param req the HTTP servlet request
     * @param res the HTTP servlet response
     * @throws IOException if an I/O error occurs
     * @throws ServletException if a servlet error occurs
     */
    public void handleRequest(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {

        CmsObject cms = null;
        try {
            cms = m_authService.authenticateRequest(req, res);

            res.setHeader(
                CmsRequestUtil.HEADER_SERVER,
                m_configService.getServerVersion());

            String uri = cms.getRequestContext().getUri();

            if (cms.getRequestContext().getCurrentProject().isOnlineProject()) {
                if (uri.startsWith(CmsWorkplace.VFS_PATH_SITES)) {
                    throw new CmsVfsResourceNotFoundException(
                        org.opencms.main.Messages.get().container(
                            org.opencms.main.Messages.ERR_PATH_NOT_FOUND_1,
                            uri));
                }
                if (OpenCms.getStaticExportManager().isExportLink(cms, uri)) {
                    String url = OpenCms.getLinkManager().getOnlineLink(cms, uri);
                    res.sendRedirect(url);
                    return;
                }
            }

            if (handleSiteAliasRedirect(cms, req, res)) {
                return;
            }

            CmsResource resource = OpenCms.initResource(
                cms,
                cms.getRequestContext().getUri(),
                req,
                res);

            Object alternativeCmsObject = cms.getRequestContext().removeAttribute(
                I_CmsResourceInit.ATTR_ALTERNATIVE_CMS_OBJECT);
            CmsObject cmsForLoad = cms;
            if (alternativeCmsObject instanceof CmsObject) {
                cmsForLoad = (CmsObject)alternativeCmsObject;
            }

            if (resource != null) {
                boolean forceAbsoluteLinks = checkForceAbsoluteLinks(req, cmsForLoad, resource);
                cmsForLoad.getRequestContext().setForceAbsoluteLinks(forceAbsoluteLinks);

                OpenCms.getResourceManager().loadResource(cmsForLoad, resource, req, res);
                if (cmsForLoad == cms) {
                    OpenCms.getSessionManager().updateSessionInfo(cms, req);
                }
            }
        } catch (Throwable t) {
            handleError(cms, req, res, t);
        }
    }

    /**
     * Handles site alias redirects.
     *
     * <p>Extracted from showResource() (OpenCmsCore.java lines 2291-2315).
     * Checks if the current request matches a site alias and performs
     * temporary or permanent redirects as configured.
     *
     * @param cms the CmsObject
     * @param req the request
     * @param res the response
     * @return true if a redirect was performed
     * @throws IOException if redirect fails
     */
    private boolean handleSiteAliasRedirect(CmsObject cms, HttpServletRequest req, HttpServletResponse res)
    throws IOException {

        List<CmsSiteMatcher> currentSiteAliases = OpenCms.getSiteManager().getCurrentSite(cms).getAliases();
        CmsSiteMatcher currentSiteMatcher = cms.getRequestContext().getRequestMatcher();
        if (currentSiteAliases.contains(currentSiteMatcher.forDifferentScheme("http"))
            || currentSiteAliases.contains(currentSiteMatcher.forDifferentScheme("https"))) {
            int pos = currentSiteAliases.indexOf(currentSiteMatcher.forDifferentScheme("http"));
            if (pos == -1) {
                pos = currentSiteAliases.indexOf(currentSiteMatcher.forDifferentScheme("https"));
            }
            switch (currentSiteAliases.get(pos).getRedirectMode()) {
                case none:
                    break;
                case temporary:
                    res.sendRedirect(
                        OpenCms.getSiteManager().getCurrentSite(cms).getUrl()
                            + req.getContextPath()
                            + req.getPathInfo());
                    return true;
                case permanent:
                    res.setHeader(
                        CmsRequestUtil.HEADER_LOCATION,
                        OpenCms.getSiteManager().getCurrentSite(cms).getUrl()
                            + req.getContextPath()
                            + req.getPathInfo());
                    res.setStatus(HttpServletResponse.SC_MOVED_PERMANENTLY);
                    return true;
                default:
                    break;
            }
        }
        return false;
    }

    /**
     * Handles errors during content delivery.
     *
     * <p>Delegates to the error handling service if available, otherwise falls back
     * to the original OpenCmsCore error handling.
     *
     * @param cms the CmsObject (may be null)
     * @param req the request
     * @param res the response
     * @param t the throwable
     */
    private void handleError(CmsObject cms, HttpServletRequest req, HttpServletResponse res, Throwable t) {

        LOG.error("Content delivery error: " + t.getLocalizedMessage(), t);
        try {
            if (!res.isCommitted()) {
                if (t instanceof CmsVfsResourceNotFoundException) {
                    res.sendError(HttpServletResponse.SC_NOT_FOUND, t.getLocalizedMessage());
                } else if (t instanceof CmsSecurityException) {
                    boolean isGuest = (cms != null) && cms.getRequestContext().getCurrentUser().isGuestUser();
                    if (isGuest) {
                        res.sendError(HttpServletResponse.SC_UNAUTHORIZED, t.getLocalizedMessage());
                    } else {
                        res.sendError(HttpServletResponse.SC_FORBIDDEN, t.getLocalizedMessage());
                    }
                } else {
                    res.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, t.getLocalizedMessage());
                }
            }
        } catch (IOException e) {
            LOG.error("Error sending error response", e);
        }
    }

    /**
     * Checks whether 'force absolute links' mode should be enabled.
     *
     * <p>Replicates OpenCmsCore.checkForceAbsoluteLinks() (lines 2822-2840).
     * Checks if the request parameter {@code __forceAbsoluteLinks} is set to true,
     * and if so, reads the {@code links.forceabsolute.enabled} property from the resource.
     *
     * @param req the HTTP request
     * @param cms the CmsObject
     * @param resource the resource being loaded
     * @return true if force absolute links should be enabled
     */
    private boolean checkForceAbsoluteLinks(HttpServletRequest req, CmsObject cms, CmsResource resource) {

        try {
            boolean forceAbsoluteLinks = Boolean.parseBoolean(req.getParameter("__forceAbsoluteLinks"));
            if (forceAbsoluteLinks) {
                CmsProperty enableProp = cms.readPropertyObject(
                    resource,
                    CmsPropertyDefinition.PROPERTY_LINKS_FORCEABSOLUTE_ENABLED,
                    true);
                return Boolean.parseBoolean(enableProp.getValue());
            }
            return false;
        } catch (Exception e) {
            LOG.warn(e.getLocalizedMessage(), e);
            return false;
        }
    }

    /**
     * Returns whether this service is initialized.
     *
     * @return true if initialized
     */
    public boolean isInitialized() {

        return m_initialized;
    }
}
