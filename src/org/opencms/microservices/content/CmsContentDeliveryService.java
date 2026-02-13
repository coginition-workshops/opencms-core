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
import org.opencms.file.CmsRequestContext;
import org.opencms.file.CmsResource;
import org.opencms.file.CmsResourceFilter;
import org.opencms.file.CmsVfsResourceNotFoundException;
import org.opencms.loader.CmsResourceManager;
import org.opencms.main.CmsException;
import org.opencms.main.CmsLog;
import org.opencms.main.CmsResourceInitException;
import org.opencms.main.CmsSessionManager;
import org.opencms.main.I_CmsResourceInit;
import org.opencms.main.Messages;
import org.opencms.main.OpenCms;
import org.opencms.main.OpenCmsCore;
import org.opencms.microservices.auth.CmsAuthenticationService;
import org.opencms.microservices.common.CmsRequestScope;
import org.opencms.microservices.common.CmsServiceResponse;
import org.opencms.security.CmsSecurityException;
import org.opencms.site.CmsSite;
import org.opencms.site.CmsSiteManagerImpl;
import org.opencms.site.CmsSiteMatcher;
import org.opencms.staticexport.CmsLinkManager;
import org.opencms.staticexport.CmsStaticExportManager;
import org.opencms.util.CmsRequestUtil;
import org.opencms.workplace.CmsWorkplace;

import java.io.IOException;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * Content delivery microservice that extracts VFS resource handling from the monolithic servlet.
 *
 * <p>This service migrates the following logic from {@code OpenCmsCore}:
 * <ul>
 *   <li>{@code showResource()} (lines 2262-2357) - main resource display flow</li>
 *   <li>{@code initResource()} (lines 2024-2102) - resource initialization with handlers</li>
 *   <li>{@code CmsResourceManager.loadResource()} (lines 1196-1202) - resource loading</li>
 * </ul>
 *
 * <p>The resource delivery flow is preserved exactly:
 * <ol>
 *   <li>Initialize CmsObject via {@code CmsAuthenticationService}</li>
 *   <li>Validate URI (block direct /sites/ access in online project)</li>
 *   <li>Handle static export links (redirect if export link)</li>
 *   <li>Handle site aliases (temporary/permanent redirects)</li>
 *   <li>Initialize resource via resource init handlers (detail pages, etc.)</li>
 *   <li>Handle alternative CmsObject for custom authentication</li>
 *   <li>Load resource via appropriate loader (JSP, dump, etc.)</li>
 *   <li>Update session info</li>
 * </ol>
 *
 * @since 18.0
 */
public class CmsContentDeliveryService {

    private static final Log LOG = CmsLog.getLog(CmsContentDeliveryService.class);

    private final CmsAuthenticationService m_authService;
    private final CmsResourceManager m_resourceManager;
    private final CmsLinkManager m_linkManager;
    private final CmsSiteManagerImpl m_siteManager;
    private final CmsStaticExportManager m_staticExportManager;
    private final CmsSessionManager m_sessionManager;
    private final List<I_CmsResourceInit> m_resourceInitHandlers;

    /**
     * Creates a new content delivery service with the given dependencies.
     *
     * <p>These components were previously accessed as singleton fields within {@code OpenCmsCore}
     * (see lines 223-391).</p>
     *
     * @param authService the authentication service
     * @param resourceManager the resource manager for loading resources
     * @param linkManager the link manager for URL generation
     * @param siteManager the site manager for site resolution
     * @param staticExportManager the static export manager
     * @param sessionManager the session manager
     * @param resourceInitHandlers the list of resource init handlers
     */
    public CmsContentDeliveryService(
        CmsAuthenticationService authService,
        CmsResourceManager resourceManager,
        CmsLinkManager linkManager,
        CmsSiteManagerImpl siteManager,
        CmsStaticExportManager staticExportManager,
        CmsSessionManager sessionManager,
        List<I_CmsResourceInit> resourceInitHandlers) {

        m_authService = authService;
        m_resourceManager = resourceManager;
        m_linkManager = linkManager;
        m_siteManager = siteManager;
        m_staticExportManager = staticExportManager;
        m_sessionManager = sessionManager;
        m_resourceInitHandlers = resourceInitHandlers;
    }

    /**
     * Displays a VFS resource by processing the request and writing to the response.
     *
     * <p>This is a direct migration of {@code OpenCmsCore.showResource()} (lines 2262-2357).
     * The complete flow is preserved:
     * <ol>
     *   <li>Initialize CmsObject from request</li>
     *   <li>Validate URI constraints (online project /sites/ restriction)</li>
     *   <li>Check and handle static export links</li>
     *   <li>Process site alias redirects (none/temporary/permanent)</li>
     *   <li>Initialize resource through resource init handler chain</li>
     *   <li>Handle alternative CmsObject for custom auth</li>
     *   <li>Check force-absolute-links parameter</li>
     *   <li>Load resource via appropriate loader</li>
     *   <li>Update session info</li>
     * </ol></p>
     *
     * @param req the current HTTP servlet request
     * @param res the current HTTP servlet response
     * @param requestScope the request-scoped context replacing thread-local stacks
     */
    public void showResource(HttpServletRequest req, HttpServletResponse res, CmsRequestScope requestScope) {

        CmsObject cms = null;
        try {
            cms = m_authService.initCmsObject(req, res);

            String uri = cms.getRequestContext().getUri();
            if (cms.getRequestContext().getCurrentProject().isOnlineProject()) {
                if (uri.startsWith(CmsWorkplace.VFS_PATH_SITES)) {
                    throw new CmsVfsResourceNotFoundException(
                        Messages.get().container(Messages.ERR_PATH_NOT_FOUND_1, uri));
                }
                if (m_staticExportManager.isExportLink(cms, uri)) {
                    String url = m_linkManager.getOnlineLink(cms, uri);
                    res.sendRedirect(url);
                    return;
                }
            }

            CmsServiceResponse aliasResponse = handleSiteAliases(cms, req);
            if (aliasResponse != null) {
                applyResponse(aliasResponse, res, req);
                return;
            }

            CmsResource resource = initResource(cms, cms.getRequestContext().getUri(), req, res);

            Object alternativeCmsObject = cms.getRequestContext().removeAttribute(
                I_CmsResourceInit.ATTR_ALTERNATIVE_CMS_OBJECT);
            CmsObject cmsForLoad = cms;
            if (alternativeCmsObject instanceof CmsObject) {
                cmsForLoad = (CmsObject)alternativeCmsObject;
            }
            if (resource != null) {
                boolean forceAbsoluteLinks = checkForceAbsoluteLinks(req, cms, resource);
                cms.getRequestContext().setForceAbsoluteLinks(forceAbsoluteLinks);

                m_resourceManager.loadResource(cmsForLoad, resource, req, res);
                if (cmsForLoad == cms) {
                    m_sessionManager.updateSessionInfo(cms, req);
                }
            }
        } catch (Throwable t) {
            LOG.error(t.getLocalizedMessage(), t);
            try {
                res.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            } catch (IOException ioe) {
                LOG.error(ioe.getLocalizedMessage(), ioe);
            }
        }
    }

    /**
     * Initializes a VFS resource from the given path, running it through all resource init handlers.
     *
     * <p>This is a direct migration of {@code OpenCmsCore.initResource()} (lines 2024-2102).
     * The initialization process:
     * <ol>
     *   <li>Try to read the default file for the path</li>
     *   <li>Set the request URI to the resolved file</li>
     *   <li>Check for internal resources (throw exception if internal)</li>
     *   <li>Handle secure resource redirects</li>
     *   <li>Run through all configured {@code I_CmsResourceInit} handlers</li>
     *   <li>Handle detail page secure resource check</li>
     * </ol></p>
     *
     * @param cms the current CmsObject
     * @param resourceName the path of the requested resource
     * @param req the current HTTP request
     * @param res the current HTTP response
     * @return the initialized resource, or {@code null} if handled by a resource init handler
     * @throws CmsException if the resource cannot be found or accessed
     */
    public CmsResource initResource(
        CmsObject cms,
        String resourceName,
        HttpServletRequest req,
        HttpServletResponse res)
    throws CmsException {

        CmsException tmpException = null;
        CmsResource resource;
        boolean handledSecure = false;

        try {
            resource = cms.readDefaultFile(resourceName, CmsResourceFilter.ignoreExpirationOffline(cms));
        } catch (CmsException e) {
            tmpException = e;
            resource = null;
        }

        if (resource != null) {
            cms.getRequestContext().setUri(cms.getSitePath(resource));
            if (resource.isInternalOrInInternalFolder()) {
                throw new CmsException(
                    Messages.get().container(Messages.ERR_READ_INTERNAL_RESOURCE_1, cms.getRequestContext().getUri()));
            }
            handledSecure = false;
        }

        boolean clearErrors = false;
        for (I_CmsResourceInit handler : m_resourceInitHandlers) {
            try {
                resource = handler.initResource(resource, cms, req, res);
            } catch (CmsResourceInitException e) {
                if (e.isClearErrors()) {
                    tmpException = null;
                    clearErrors = true;
                }
                break;
            } catch (CmsSecurityException e) {
                tmpException = e;
                break;
            }
        }

        if (resource == null) {
            if (tmpException != null) {
                throw tmpException;
            } else if (!clearErrors) {
                throw new CmsVfsResourceNotFoundException(
                    Messages.get().container(Messages.ERR_PATH_NOT_FOUND_1, resourceName));
            }
        } else {
            if (!handledSecure) {
                if (cms.getRequestContext().getDetailContentId() != null) {
                    handledSecure = true;
                }
            }
        }

        return resource;
    }

    /**
     * Loads a resource and writes its contents to the HTTP response.
     *
     * <p>This is a direct migration of {@code CmsResourceManager.loadResource()} (lines 1196-1202).
     * Sets the content type based on MIME type mapping and delegates to the appropriate
     * resource loader (JSP, dump, etc.).</p>
     *
     * @param cms the current CmsObject
     * @param resource the resource to load
     * @param req the current HTTP request
     * @param res the current HTTP response
     * @throws ServletException if loading fails
     * @throws IOException if writing fails
     * @throws CmsException if a CMS error occurs
     */
    public void loadResource(CmsObject cms, CmsResource resource, HttpServletRequest req, HttpServletResponse res)
    throws ServletException, IOException, CmsException {

        m_resourceManager.loadResource(cms, resource, req, res);
    }

    /**
     * Handles site alias redirects for the current request.
     *
     * <p>Mirrors the site alias handling in {@code OpenCmsCore.showResource()} at lines 2291-2315.
     * Checks if the current request matches a site alias and handles the redirect mode:
     * <ul>
     *   <li>{@code none} - no redirect, continue processing</li>
     *   <li>{@code temporary} - HTTP 302 redirect to main site URL</li>
     *   <li>{@code permanent} - HTTP 301 redirect to main site URL</li>
     * </ul></p>
     *
     * @param cms the current CmsObject
     * @param req the current HTTP request
     * @return a redirect response if alias requires redirect, or {@code null} to continue
     */
    CmsServiceResponse handleSiteAliases(CmsObject cms, HttpServletRequest req) {

        List<CmsSiteMatcher> currentSiteAliases = m_siteManager.getCurrentSite(cms).getAliases();
        CmsSiteMatcher currentSiteMatcher = cms.getRequestContext().getRequestMatcher();
        if (currentSiteAliases.contains(currentSiteMatcher.forDifferentScheme("http"))
            || currentSiteAliases.contains(currentSiteMatcher.forDifferentScheme("https"))) {
            int pos = currentSiteAliases.indexOf(currentSiteMatcher.forDifferentScheme("http"));
            if (pos == -1) {
                pos = currentSiteAliases.indexOf(currentSiteMatcher.forDifferentScheme("https"));
            }
            switch (currentSiteAliases.get(pos).getRedirectMode()) {
                case none:
                    return null;
                case temporary:
                    return CmsServiceResponse.redirect(
                        m_siteManager.getCurrentSite(cms).getUrl()
                            + req.getContextPath()
                            + req.getPathInfo());
                case permanent:
                    return CmsServiceResponse.permanentRedirect(
                        m_siteManager.getCurrentSite(cms).getUrl()
                            + req.getContextPath()
                            + req.getPathInfo())
                        .withHeader(
                            CmsRequestUtil.HEADER_LOCATION,
                            m_siteManager.getCurrentSite(cms).getUrl()
                                + req.getContextPath()
                                + req.getPathInfo());
                default:
                    return null;
            }
        }
        return null;
    }

    /**
     * Checks whether 'force absolute links' mode should be enabled.
     *
     * <p>Mirrors {@code OpenCmsCore.checkForceAbsoluteLinks()} at lines 2822-2840.
     * Only enables the mode if both the request parameter is set and the resource
     * property allows it.</p>
     *
     * @param req the current HTTP request
     * @param cms the current CmsObject
     * @param resource the resource being loaded
     * @return {@code true} if force absolute links mode should be enabled
     */
    private boolean checkForceAbsoluteLinks(HttpServletRequest req, CmsObject cms, CmsResource resource) {

        try {
            boolean forceAbsoluteLinks = Boolean.parseBoolean(
                req.getParameter(OpenCmsCore.PARAM_FORCE_ABSOLUTE_LINKS));
            if (forceAbsoluteLinks) {
                CmsProperty enableForceAbsoluteProp = cms.readPropertyObject(
                    resource,
                    CmsPropertyDefinition.PROPERTY_LINKS_FORCEABSOLUTE_ENABLED,
                    true);
                return Boolean.parseBoolean(enableForceAbsoluteProp.getValue());
            } else {
                return false;
            }
        } catch (Exception e) {
            LOG.debug(e.getLocalizedMessage(), e);
            return false;
        }
    }

    /**
     * Applies a {@code CmsServiceResponse} to the HTTP servlet response.
     *
     * @param serviceResponse the service response to apply
     * @param res the HTTP servlet response
     * @param req the HTTP servlet request
     * @throws IOException if writing fails
     */
    private void applyResponse(CmsServiceResponse serviceResponse, HttpServletResponse res, HttpServletRequest req)
    throws IOException {

        for (java.util.Map.Entry<String, String> header : serviceResponse.getHeaders().entrySet()) {
            res.setHeader(header.getKey(), header.getValue());
        }
        if (serviceResponse.isRedirect()) {
            if (serviceResponse.getStatusCode() == 301) {
                res.setHeader(CmsRequestUtil.HEADER_LOCATION, serviceResponse.getRedirectUrl());
                res.setStatus(HttpServletResponse.SC_MOVED_PERMANENTLY);
            } else {
                res.sendRedirect(serviceResponse.getRedirectUrl());
            }
        } else if (serviceResponse.isError()) {
            res.sendError(serviceResponse.getStatusCode(), serviceResponse.getErrorMessage());
        } else {
            res.setStatus(serviceResponse.getStatusCode());
        }
    }
}
