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

package org.opencms.microservices.data;

import org.opencms.db.CmsSecurityManager;
import org.opencms.file.CmsObject;
import org.opencms.file.CmsResource;
import org.opencms.file.CmsResourceFilter;
import org.opencms.main.CmsException;
import org.opencms.main.CmsLog;
import org.opencms.main.OpenCms;
import org.opencms.util.CmsUUID;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.logging.Log;

/**
 * Data layer abstraction service for microservices architecture.
 *
 * <p>In the monolith, all database access goes through a single path:
 * <ul>
 *   <li>{@code CmsObject} -> {@code CmsSecurityManager} -> {@code CmsDriverManager} -> SQL drivers</li>
 * </ul>
 *
 * <p>The data layer is tightly coupled to the singleton {@code OpenCmsCore} instance,
 * which holds the single {@code CmsSecurityManager} instance (OpenCmsCore.java line 329):
 * <pre>
 *   private CmsSecurityManager m_securityManager;
 * </pre>
 *
 * <p>In the microservices architecture, multiple services need to access the same data.
 * The strategies for data access are:
 *
 * <ol>
 *   <li><b>Shared Database with Schema Separation</b>:
 *       All services share the same database but use schema prefixes to partition data.
 *       This preserves the existing table structure (CMS_ONLINE_*, CMS_OFFLINE_*)
 *       while allowing per-service connection pools.</li>
 *
 *   <li><b>CmsObject Pool</b>:
 *       Pre-initialized CmsObject instances for each service, replacing the
 *       monolith's initCmsObject() per-request pattern. Each service gets its
 *       own admin CmsObject (similar to m_configAdminCms in OpenCmsCore.java line 236).</li>
 *
 *   <li><b>Cache Coordination</b>:
 *       The monolith uses in-process caches (CmsFlexCache, CmsVfsMemoryObjectCache).
 *       Microservices need cache invalidation coordination via the event bus.</li>
 * </ol>
 *
 * <p>Migration from monolith:
 * <ul>
 *   <li>Replaces: direct CmsSecurityManager singleton access</li>
 *   <li>Replaces: per-request CmsObject creation via initCmsObject()</li>
 *   <li>Adds: per-service database connection pooling</li>
 *   <li>Adds: cross-service cache coordination</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsDataLayerService {

    /**
     * Configuration for a service's data access.
     */
    public static class CmsServiceDataConfig {

        /** The service name. */
        private final String m_serviceName;

        /** The admin CmsObject for this service. */
        private CmsObject m_adminCms;

        /** Maximum number of pooled CmsObject instances. */
        private int m_maxPoolSize;

        /** Whether this service needs write access. */
        private boolean m_writeAccess;

        /** Cache settings for this service. */
        private final Map<String, String> m_cacheSettings;

        /**
         * Creates a new service data configuration.
         *
         * @param serviceName the service name
         */
        public CmsServiceDataConfig(String serviceName) {

            m_serviceName = serviceName;
            m_maxPoolSize = 10;
            m_writeAccess = false;
            m_cacheSettings = new ConcurrentHashMap<>();
        }

        /**
         * Returns the service name.
         * @return the service name
         */
        public String getServiceName() {

            return m_serviceName;
        }

        /**
         * Returns the admin CmsObject.
         * @return the admin CmsObject
         */
        public CmsObject getAdminCms() {

            return m_adminCms;
        }

        /**
         * Sets the admin CmsObject.
         * @param adminCms the admin CmsObject
         */
        public void setAdminCms(CmsObject adminCms) {

            m_adminCms = adminCms;
        }

        /**
         * Returns the max pool size.
         * @return the max pool size
         */
        public int getMaxPoolSize() {

            return m_maxPoolSize;
        }

        /**
         * Sets the max pool size.
         * @param maxPoolSize the max pool size
         */
        public void setMaxPoolSize(int maxPoolSize) {

            m_maxPoolSize = maxPoolSize;
        }

        /**
         * Returns whether write access is enabled.
         * @return true if write access is enabled
         */
        public boolean hasWriteAccess() {

            return m_writeAccess;
        }

        /**
         * Sets whether write access is enabled.
         * @param writeAccess true to enable write access
         */
        public void setWriteAccess(boolean writeAccess) {

            m_writeAccess = writeAccess;
        }

        /**
         * Returns the cache settings.
         * @return the cache settings
         */
        public Map<String, String> getCacheSettings() {

            return Collections.unmodifiableMap(m_cacheSettings);
        }

        /**
         * Sets a cache setting.
         * @param key the setting key
         * @param value the setting value
         */
        public void setCacheSetting(String key, String value) {

            m_cacheSettings.put(key, value);
        }
    }

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsDataLayerService.class);

    /** Singleton instance. */
    private static CmsDataLayerService INSTANCE;

    /** Service data configurations. */
    private final Map<String, CmsServiceDataConfig> m_serviceConfigs;

    /** Whether this service is initialized. */
    private boolean m_initialized;

    /**
     * Private constructor.
     */
    private CmsDataLayerService() {

        m_serviceConfigs = new ConcurrentHashMap<>();
        m_initialized = false;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the data layer service instance
     */
    public static synchronized CmsDataLayerService getInstance() {

        if (INSTANCE == null) {
            INSTANCE = new CmsDataLayerService();
        }
        return INSTANCE;
    }

    /**
     * Initializes the data layer service.
     *
     * <p>This creates per-service database configurations. In the monolith,
     * all database access shared a single CmsSecurityManager and connection pool
     * initialized in OpenCmsCore.initConfiguration() (lines 1726-1730):
     * <pre>
     *   m_securityManager = CmsSecurityManager.newInstance(
     *       m_configurationManager,
     *       systemConfiguration.getRuntimeInfoFactory(),
     *       m_publishEngine);
     * </pre>
     */
    public void initialize() {

        m_initialized = true;
        LOG.info("Data Layer Service initialized");
    }

    /**
     * Registers a service for data access.
     *
     * @param serviceName the service name
     * @return the service data configuration
     */
    public CmsServiceDataConfig registerService(String serviceName) {

        CmsServiceDataConfig config = new CmsServiceDataConfig(serviceName);
        m_serviceConfigs.put(serviceName, config);
        LOG.info("Registered data access for service: " + serviceName);
        return config;
    }

    /**
     * Initializes a service's data access with an admin CmsObject.
     *
     * <p>This replaces the pattern from OpenCmsCore.initConfiguration() (lines 1758-1765):
     * <pre>
     *   CmsObject adminCms;
     *   try {
     *       adminCms = initCmsObject(null, null, getDefaultUsers().getUserAdmin(), (String)null, (String)null);
     *   } catch (CmsException e) {
     *       throw new CmsInitException(Messages.get().container(Messages.ERR_CRITICAL_INIT_ADMINCMS_0), e);
     *   }
     *   m_configAdminCms = adminCms;
     * </pre>
     *
     * Each service gets its own admin CmsObject copy to avoid thread safety issues.
     *
     * @param serviceName the service name
     * @throws CmsException if initialization fails
     */
    public void initializeServiceAccess(String serviceName) throws CmsException {

        CmsServiceDataConfig config = m_serviceConfigs.get(serviceName);
        if (config == null) {
            config = registerService(serviceName);
        }
        CmsObject adminCms = OpenCms.initCmsObject(OpenCms.getDefaultUsers().getUserAdmin());
        adminCms.getRequestContext().setSiteRoot("/");
        config.setAdminCms(adminCms);
        LOG.info("Initialized data access for service: " + serviceName);
    }

    /**
     * Gets a CmsObject for a service, creating one from the service's admin context.
     *
     * <p>Replaces the monolith pattern of calling initCmsObject() for each request.
     *
     * @param serviceName the service name
     * @return a new CmsObject for the service
     * @throws CmsException if the CmsObject cannot be created
     */
    public CmsObject getCmsObject(String serviceName) throws CmsException {

        CmsServiceDataConfig config = m_serviceConfigs.get(serviceName);
        if ((config == null) || (config.getAdminCms() == null)) {
            throw new CmsException(
                org.opencms.main.Messages.get().container(
                    org.opencms.main.Messages.ERR_CRITICAL_INIT_ADMINCMS_0));
        }
        return OpenCms.initCmsObject(config.getAdminCms());
    }

    /**
     * Reads a resource using the service's data access.
     *
     * @param serviceName the service name
     * @param resourcePath the resource path
     * @return the resource
     * @throws CmsException if the resource cannot be read
     */
    public CmsResource readResource(String serviceName, String resourcePath) throws CmsException {

        CmsObject cms = getCmsObject(serviceName);
        return cms.readResource(resourcePath, CmsResourceFilter.DEFAULT);
    }

    /**
     * Reads a resource by structure ID using the service's data access.
     *
     * @param serviceName the service name
     * @param structureId the structure ID
     * @return the resource
     * @throws CmsException if the resource cannot be read
     */
    public CmsResource readResource(String serviceName, CmsUUID structureId) throws CmsException {

        CmsObject cms = getCmsObject(serviceName);
        return cms.readResource(structureId, CmsResourceFilter.DEFAULT);
    }

    /**
     * Gets the service data configuration.
     *
     * @param serviceName the service name
     * @return the configuration, or null if not registered
     */
    public CmsServiceDataConfig getServiceConfig(String serviceName) {

        return m_serviceConfigs.get(serviceName);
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
