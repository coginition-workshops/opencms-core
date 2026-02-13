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

package org.opencms.microservices.shared.auth;

import org.opencms.file.CmsObject;
import org.opencms.file.CmsRequestContext;
import org.opencms.file.CmsUser;
import org.opencms.main.CmsException;
import org.opencms.main.CmsLog;
import org.opencms.main.CmsSessionInfo;
import org.opencms.main.OpenCms;
import org.opencms.site.CmsSite;
import org.opencms.util.CmsUUID;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;

/**
 * Microservice authentication service that replaces the monolithic initCmsObject() authentication.
 *
 * <p>In the original monolith, authentication was handled through:
 * <ul>
 *   <li>{@code OpenCmsCore.initCmsObject(req, res)} - session-based auth</li>
 *   <li>{@code OpenCmsCore.initCmsObjectFromSession(req)} - restoring sessions</li>
 *   <li>{@code I_CmsAuthorizationHandler.initCmsObject(req)} - authorization handler auth</li>
 * </ul>
 *
 * <p>This service externalizes authentication into a standalone component that can be used
 * by all microservices independently, replacing the thread-local CmsObject pattern with
 * a token-based approach suitable for distributed services.
 *
 * <p>Migration from monolith:
 * <ul>
 *   <li>Replaces: {@code OpenCmsCore.initCmsObject(HttpServletRequest, HttpServletResponse)}</li>
 *   <li>Replaces: {@code OpenCmsCore.initCmsObjectFromSession(HttpServletRequest)}</li>
 *   <li>Token generation replaces: session-cookie based user tracking</li>
 *   <li>Token validation replaces: {@code CmsSessionManager.getSessionInfo()} lookups</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsAuthenticationService {

    /** Header name for the service authentication token. */
    public static final String HEADER_AUTH_TOKEN = "X-Opencms-Auth-Token";

    /** Header name for passing the authenticated user name between services. */
    public static final String HEADER_AUTH_USER = "X-Opencms-Auth-User";

    /** Header name for passing the site root between services. */
    public static final String HEADER_SITE_ROOT = "X-Opencms-Site-Root";

    /** Header name for passing the project name between services. */
    public static final String HEADER_PROJECT = "X-Opencms-Project";

    /** Header name for passing the request URI between services. */
    public static final String HEADER_REQUEST_URI = "X-Opencms-Request-Uri";

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsAuthenticationService.class);

    /** Singleton instance. */
    private static CmsAuthenticationService INSTANCE;

    /** Token cache mapping tokens to authenticated user names. */
    private final Map<String, CmsTokenInfo> m_tokenCache;

    /** The token secret used for generating tokens. */
    private final String m_tokenSecret;

    /** Scheduled executor for periodic token cleanup. */
    private final ScheduledExecutorService m_cleanupExecutor;

    /** The default token expiry time in milliseconds (30 minutes, matching session-config in web.xml). */
    private static final long DEFAULT_TOKEN_EXPIRY_MS = 30 * 60 * 1000;

    /** Atomic counter for unique token generation. */
    private static final AtomicLong TOKEN_COUNTER = new AtomicLong(0);

    /**
     * Token information stored in the cache.
     */
    public static class CmsTokenInfo {

        /** The authenticated user name. */
        private final String m_userName;

        /** The site root for this token. */
        private final String m_siteRoot;

        /** The project name. */
        private final String m_projectName;

        /** Token creation time. */
        private final long m_creationTime;

        /** Token expiry time. */
        private final long m_expiryTime;

        /**
         * Creates a new token info.
         *
         * @param userName the user name
         * @param siteRoot the site root
         * @param projectName the project name
         * @param expiryMs the expiry time in milliseconds from now
         */
        public CmsTokenInfo(String userName, String siteRoot, String projectName, long expiryMs) {

            m_userName = userName;
            m_siteRoot = siteRoot;
            m_projectName = projectName;
            m_creationTime = System.currentTimeMillis();
            m_expiryTime = m_creationTime + expiryMs;
        }

        /**
         * Returns the user name.
         * @return the user name
         */
        public String getUserName() {

            return m_userName;
        }

        /**
         * Returns the site root.
         * @return the site root
         */
        public String getSiteRoot() {

            return m_siteRoot;
        }

        /**
         * Returns the project name.
         * @return the project name
         */
        public String getProjectName() {

            return m_projectName;
        }

        /**
         * Checks if this token is expired.
         * @return true if expired
         */
        public boolean isExpired() {

            return System.currentTimeMillis() > m_expiryTime;
        }

        /**
         * Returns the creation time.
         * @return the creation time in milliseconds
         */
        public long getCreationTime() {

            return m_creationTime;
        }
    }

    /**
     * Private constructor for singleton.
     *
     * @param tokenSecret the secret used for token generation
     */
    private CmsAuthenticationService(String tokenSecret) {

        m_tokenCache = new ConcurrentHashMap<>();
        m_tokenSecret = tokenSecret;
        m_cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "CmsAuthTokenCleanup");
            t.setDaemon(true);
            return t;
        });
        m_cleanupExecutor.scheduleAtFixedRate(this::cleanupExpiredTokens, 5, 5, TimeUnit.MINUTES);
    }

    /**
     * Returns the singleton instance, creating it if necessary.
     *
     * @return the authentication service instance
     */
    public static synchronized CmsAuthenticationService getInstance() {

        if (INSTANCE == null) {
            String secret = String.valueOf(System.currentTimeMillis()) + "-opencms-microservice-auth";
            INSTANCE = new CmsAuthenticationService(secret);
        }
        return INSTANCE;
    }

    /**
     * Authenticates a request and returns a CmsObject, preserving the original
     * monolithic authentication flow from OpenCmsCore.initCmsObject().
     *
     * <p>Original flow (OpenCmsCore.java lines 1248-1335):
     * <ol>
     *   <li>Try to restore session via initCmsObjectFromSession(req)</li>
     *   <li>If that fails, try authorization handler</li>
     *   <li>If that fails, fall back to Guest user</li>
     * </ol>
     *
     * <p>New flow:
     * <ol>
     *   <li>Check for service token in X-Opencms-Auth-Token header</li>
     *   <li>If present and valid, create CmsObject from token info</li>
     *   <li>Otherwise delegate to original OpenCmsCore.initCmsObject()</li>
     *   <li>Generate token for the authenticated session</li>
     * </ol>
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @return the authenticated CmsObject
     * @throws IOException if authentication fails
     * @throws CmsException if CMS initialization fails
     */
    public CmsObject authenticateRequest(HttpServletRequest req, HttpServletResponse res)
    throws IOException, CmsException {

        String token = req.getHeader(HEADER_AUTH_TOKEN);
        if (token != null) {
            CmsTokenInfo tokenInfo = validateToken(token);
            if (tokenInfo != null) {
                CmsObject cms = OpenCms.initCmsObject(tokenInfo.getUserName());
                if (tokenInfo.getSiteRoot() != null) {
                    cms.getRequestContext().setSiteRoot(tokenInfo.getSiteRoot());
                }
                return cms;
            }
        }

        CmsObject cms = initCmsObjectFromOriginalChain(req, res);
        String newToken = generateToken(cms);
        res.setHeader(HEADER_AUTH_TOKEN, newToken);
        return cms;
    }

    /**
     * Generates an authentication token for the given CmsObject.
     *
     * <p>This replaces the session-based tracking that was done in the monolith via
     * {@code CmsSessionManager.updateSessionInfo(cms, req)} (called in showResource(),
     * invokeGwtService(), and CmsUIServlet.service()).
     *
     * @param cms the authenticated CmsObject
     * @return the generated token string
     */
    public String generateToken(CmsObject cms) {

        CmsRequestContext context = cms.getRequestContext();
        CmsUser user = context.getCurrentUser();
        String siteRoot = context.getSiteRoot();
        String projectName = context.getCurrentProject().getName();

        String tokenData = user.getName() + ":" + siteRoot + ":" + projectName + ":" + TOKEN_COUNTER.incrementAndGet();
        String token = hashToken(tokenData);

        CmsTokenInfo tokenInfo = new CmsTokenInfo(user.getName(), siteRoot, projectName, DEFAULT_TOKEN_EXPIRY_MS);
        m_tokenCache.put(token, tokenInfo);

        return token;
    }

    /**
     * Validates a token and returns the associated token info.
     *
     * @param token the token to validate
     * @return the token info, or null if invalid/expired
     */
    public CmsTokenInfo validateToken(String token) {

        CmsTokenInfo info = m_tokenCache.get(token);
        if (info == null) {
            return null;
        }
        if (info.isExpired()) {
            m_tokenCache.remove(token);
            return null;
        }
        return info;
    }

    /**
     * Invalidates (revokes) a token.
     *
     * @param token the token to invalidate
     */
    public void invalidateToken(String token) {

        m_tokenCache.remove(token);
    }

    /**
     * Removes all expired tokens from the cache.
     * Should be called periodically by a scheduled task.
     */
    public void cleanupExpiredTokens() {

        long now = System.currentTimeMillis();
        m_tokenCache.entrySet().removeIf(entry -> entry.getValue().isExpired());
        if (LOG.isDebugEnabled()) {
            LOG.debug("Token cleanup completed, remaining tokens: " + m_tokenCache.size());
        }
    }

    /**
     * Extracts authentication context headers from a CmsObject for inter-service communication.
     *
     * <p>In the monolith, the CmsObject was passed via thread-local storage
     * (OpenCmsServlet.currentRequestStack). In the microservice architecture,
     * authentication context is passed via HTTP headers between services.
     *
     * @param cms the CmsObject
     * @return a map of header name to header value
     */
    public Map<String, String> extractAuthHeaders(CmsObject cms) {

        Map<String, String> headers = new ConcurrentHashMap<>();
        CmsRequestContext ctx = cms.getRequestContext();
        headers.put(HEADER_AUTH_USER, ctx.getCurrentUser().getName());
        headers.put(HEADER_SITE_ROOT, ctx.getSiteRoot());
        headers.put(HEADER_PROJECT, ctx.getCurrentProject().getName());
        headers.put(HEADER_REQUEST_URI, ctx.getUri());
        String token = generateToken(cms);
        headers.put(HEADER_AUTH_TOKEN, token);
        return headers;
    }

    /**
     * Gets the number of active (non-expired) tokens.
     *
     * @return the number of active tokens
     */
    public int getActiveTokenCount() {

        return (int)m_tokenCache.values().stream().filter(info -> !info.isExpired()).count();
    }

    /**
     * Creates a hash of the token data using SHA-256.
     *
     * @param data the data to hash
     * @return the Base64-encoded hash
     */
    private String hashToken(String data) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((data + m_tokenSecret).getBytes(StandardCharsets.UTF_8));
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 is required by the JCA specification but is not available", e);
        }
    }

    /**
     * Replicates the 3-step authentication chain from OpenCmsCore.initCmsObject(req, res).
     *
     * <p>Original flow (OpenCmsCore.java lines 1248-1335):
     * <ol>
     *   <li>Try to restore session via session manager</li>
     *   <li>Try the authorization handler (HTTP Basic, persistent login cookies)</li>
     *   <li>Fall back to Guest user</li>
     * </ol>
     *
     * @param req the HTTP request
     * @param res the HTTP response
     * @return the authenticated CmsObject
     * @throws IOException if an I/O error occurs
     * @throws CmsException if CMS initialization fails
     */
    private CmsObject initCmsObjectFromOriginalChain(HttpServletRequest req, HttpServletResponse res)
    throws IOException, CmsException {

        CmsSessionInfo sessionInfo = OpenCms.getSessionManager().getSessionInfo(req);
        if (sessionInfo != null) {
            CmsUUID userId = sessionInfo.getUserId();
            CmsSite site = OpenCms.getSiteManager().matchRequest(req);
            String siteRoot = sessionInfo.getSiteRoot();
            if (siteRoot == null) {
                siteRoot = site.getSiteRoot();
            }
            try {
                CmsObject cms = OpenCms.initCmsObject(OpenCms.getDefaultUsers().getUserGuest());
                CmsUser user = cms.readUser(userId);
                CmsObject sessionCms = OpenCms.initCmsObject(user.getName());
                sessionCms.getRequestContext().setSiteRoot(siteRoot);
                sessionCms.getRequestContext().setCurrentProject(
                    sessionCms.readProject(sessionInfo.getProject()));
                return sessionCms;
            } catch (CmsException e) {
                LOG.debug("Failed to restore session for user " + userId, e);
            }
        }

        try {
            CmsObject handlerCms = OpenCms.getAuthorizationHandler().initCmsObject(req);
            if (handlerCms != null) {
                return handlerCms;
            }
        } catch (Exception e) {
            LOG.debug("Authorization handler failed", e);
        }

        CmsSite site = OpenCms.getSiteManager().matchRequest(req);
        CmsObject guestCms = OpenCms.initCmsObject(OpenCms.getDefaultUsers().getUserGuest());
        guestCms.getRequestContext().setSiteRoot(site.getSiteRoot());
        return guestCms;
    }

    /**
     * Shuts down the authentication service, stopping the scheduled cleanup executor.
     */
    public void shutdown() {

        m_cleanupExecutor.shutdownNow();
        LOG.info("Authentication service shutdown complete");
    }
}
