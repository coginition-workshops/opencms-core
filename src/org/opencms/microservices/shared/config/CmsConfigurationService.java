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

package org.opencms.microservices.shared.config;

import org.opencms.configuration.CmsConfigurationManager;
import org.opencms.configuration.CmsSystemConfiguration;
import org.opencms.db.CmsDefaultUsers;
import org.opencms.main.CmsLog;
import org.opencms.main.OpenCms;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.logging.Log;

/**
 * Centralized configuration service for the microservices architecture.
 *
 * <p>In the original monolith, configuration was managed through:
 * <ul>
 *   <li>{@code CmsConfigurationManager} - XML configuration parsing</li>
 *   <li>{@code OpenCmsCore.m_configurationManager} - singleton access</li>
 *   <li>{@code OpenCms.getSystemInfo()} - system information</li>
 *   <li>Various manager objects initialized in {@code OpenCmsCore.initConfiguration()}</li>
 * </ul>
 *
 * <p>This service provides a unified configuration interface for all microservices,
 * replacing the direct singleton access pattern with a queryable service that
 * supports configuration distribution across service boundaries.
 *
 * <p>Migration from monolith:
 * <ul>
 *   <li>Wraps: {@code OpenCmsCore.getConfigurationManager()}</li>
 *   <li>Wraps: {@code OpenCms.getSystemInfo()}</li>
 *   <li>Replaces direct access to: system properties, site configuration, default users</li>
 *   <li>Adds: service-specific configuration scoping</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsConfigurationService {

    /** Configuration key for the database pool names. */
    public static final String CONFIG_DB_POOL_NAMES = "db.pool.names";

    /** Configuration key for the default file names. */
    public static final String CONFIG_DEFAULT_FILES = "default.files";

    /** Configuration key for the server version. */
    public static final String CONFIG_SERVER_VERSION = "server.version";

    /** Configuration key for the webapp name. */
    public static final String CONFIG_WEBAPP_NAME = "webapp.name";

    /** Configuration key for the servlet path. */
    public static final String CONFIG_SERVLET_PATH = "servlet.path";

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsConfigurationService.class);

    /** Singleton instance. */
    private static CmsConfigurationService INSTANCE;

    /** Service-specific configuration overrides. */
    private final Map<String, Map<String, String>> m_serviceConfigs;

    /** Global configuration properties. */
    private final Map<String, String> m_globalConfig;

    /** Whether this service has been initialized. */
    private boolean m_initialized;

    /**
     * Private constructor for singleton.
     */
    private CmsConfigurationService() {

        m_serviceConfigs = new ConcurrentHashMap<>();
        m_globalConfig = new ConcurrentHashMap<>();
        m_initialized = false;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the configuration service instance
     */
    public static synchronized CmsConfigurationService getInstance() {

        if (INSTANCE == null) {
            INSTANCE = new CmsConfigurationService();
        }
        return INSTANCE;
    }

    /**
     * Initializes the configuration service by loading configuration from
     * the OpenCms configuration manager.
     *
     * <p>This replaces the direct configuration access pattern used throughout the monolith:
     * {@code OpenCmsCore.getInstance().getConfigurationManager()}
     *
     * <p>Original initialization in OpenCmsCore.initConfiguration() (lines 1432-1912):
     * <ol>
     *   <li>Load system configuration from opencms-system.xml</li>
     *   <li>Load sites configuration</li>
     *   <li>Load scheduler, variables, VFS, import/export, search, workplace configs</li>
     *   <li>Load module configuration</li>
     * </ol>
     */
    public void initialize() {

        if (m_initialized) {
            LOG.warn("Configuration service already initialized");
            return;
        }

        try {
            m_globalConfig.put(CONFIG_SERVER_VERSION, OpenCms.getSystemInfo().getVersion());
            m_globalConfig.put(CONFIG_WEBAPP_NAME, OpenCms.getSystemInfo().getWebApplicationName());
            m_globalConfig.put(CONFIG_SERVLET_PATH, OpenCms.getSystemInfo().getServletPath());

            List<String> defaultFiles = OpenCms.getDefaultFiles();
            if (defaultFiles != null) {
                m_globalConfig.put(CONFIG_DEFAULT_FILES, String.join(",", defaultFiles));
            }

            CmsDefaultUsers defaultUsers = OpenCms.getDefaultUsers();
            if (defaultUsers != null) {
                m_globalConfig.put("default.user.guest", defaultUsers.getUserGuest());
                m_globalConfig.put("default.user.admin", defaultUsers.getUserAdmin());
                m_globalConfig.put("default.user.export", defaultUsers.getUserExport());
                m_globalConfig.put("default.user.deletedresource", defaultUsers.getUserDeletedResource());
                m_globalConfig.put("default.group.administrators", defaultUsers.getGroupAdministrators());
                m_globalConfig.put("default.group.users", defaultUsers.getGroupUsers());
                m_globalConfig.put("default.group.guests", defaultUsers.getGroupGuests());
            }

            m_initialized = true;
            LOG.info("Configuration service initialized successfully");
        } catch (Exception e) {
            LOG.error("Failed to initialize configuration service", e);
        }
    }

    /**
     * Gets a global configuration value.
     *
     * @param key the configuration key
     * @return the value, or null if not found
     */
    public String getGlobalConfig(String key) {

        return m_globalConfig.get(key);
    }

    /**
     * Gets a global configuration value with a default.
     *
     * @param key the configuration key
     * @param defaultValue the default value
     * @return the value, or the default if not found
     */
    public String getGlobalConfig(String key, String defaultValue) {

        return m_globalConfig.getOrDefault(key, defaultValue);
    }

    /**
     * Sets a global configuration value.
     *
     * @param key the configuration key
     * @param value the value
     */
    public void setGlobalConfig(String key, String value) {

        m_globalConfig.put(key, value);
    }

    /**
     * Gets the configuration for a specific service.
     *
     * @param serviceName the service name
     * @return the service configuration map (unmodifiable)
     */
    public Map<String, String> getServiceConfig(String serviceName) {

        Map<String, String> config = m_serviceConfigs.get(serviceName);
        if (config == null) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(config);
    }

    /**
     * Gets a specific configuration value for a service.
     *
     * @param serviceName the service name
     * @param key the configuration key
     * @return the value, or null if not found
     */
    public String getServiceConfig(String serviceName, String key) {

        Map<String, String> config = m_serviceConfigs.get(serviceName);
        if (config == null) {
            return m_globalConfig.get(key);
        }
        String value = config.get(key);
        return (value != null) ? value : m_globalConfig.get(key);
    }

    /**
     * Sets a configuration value for a specific service.
     *
     * @param serviceName the service name
     * @param key the configuration key
     * @param value the value
     */
    public void setServiceConfig(String serviceName, String key, String value) {

        m_serviceConfigs.computeIfAbsent(serviceName, k -> new ConcurrentHashMap<>()).put(key, value);
    }

    /**
     * Returns all global configuration as an unmodifiable map.
     *
     * @return the global configuration map
     */
    public Map<String, String> getAllGlobalConfig() {

        return Collections.unmodifiableMap(m_globalConfig);
    }

    /**
     * Checks if the service has been initialized.
     *
     * @return true if initialized
     */
    public boolean isInitialized() {

        return m_initialized;
    }

    /**
     * Returns the default file names configured for directory access.
     *
     * <p>Replaces: {@code OpenCmsCore.getInstance().getDefaultFiles()}
     *
     * @return the list of default file names
     */
    public List<String> getDefaultFiles() {

        return OpenCms.getDefaultFiles();
    }

    /**
     * Returns the server version string.
     *
     * <p>Replaces: {@code OpenCmsCore.getInstance().getSystemInfo().getVersion()}
     * Used in response headers: {@code res.setHeader(CmsRequestUtil.HEADER_SERVER, version)}
     *
     * @return the version string
     */
    public String getServerVersion() {

        return m_globalConfig.getOrDefault(CONFIG_SERVER_VERSION, "OpenCms/Microservices");
    }
}
