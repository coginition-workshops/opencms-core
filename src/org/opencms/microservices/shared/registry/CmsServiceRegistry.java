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

package org.opencms.microservices.shared.registry;

import org.opencms.main.CmsLog;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.logging.Log;

/**
 * Service registry for microservice discovery and health monitoring.
 *
 * <p>In the original monolith, all components were accessed through the OpenCmsCore singleton:
 * <ul>
 *   <li>{@code OpenCmsCore.getInstance().getADEManager()}</li>
 *   <li>{@code OpenCmsCore.getInstance().getSiteManager()}</li>
 *   <li>{@code OpenCmsCore.getInstance().getSecurityManager()}</li>
 *   <li>etc.</li>
 * </ul>
 *
 * <p>In the microservices architecture, services need a way to discover and communicate
 * with each other without direct singleton references. This registry provides:
 * <ul>
 *   <li>Service registration with health status</li>
 *   <li>Service discovery by name</li>
 *   <li>Health check coordination</li>
 *   <li>Dependency tracking between services</li>
 * </ul>
 *
 * <p>Migration from monolith:
 * <ul>
 *   <li>Replaces: direct OpenCmsCore.getInstance().getXXXManager() calls</li>
 *   <li>Replaces: the singleton access pattern with service discovery</li>
 *   <li>Adds: health monitoring absent from monolith</li>
 *   <li>Adds: service dependency tracking</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsServiceRegistry {

    /**
     * Health status for a registered service.
     */
    public enum ServiceHealth {

        /** Service is starting up. */
        STARTING,

        /** Service is healthy and accepting requests. */
        HEALTHY,

        /** Service is degraded but still functional. */
        DEGRADED,

        /** Service is unhealthy and not accepting requests. */
        UNHEALTHY,

        /** Service is shutting down. */
        STOPPING,

        /** Service is stopped. */
        STOPPED
    }

    /**
     * Registration info for a service.
     */
    public static class CmsServiceInfo {

        /** The service name. */
        private final String m_name;

        /** The service endpoint URL. */
        private String m_endpointUrl;

        /** Current health status. */
        private volatile ServiceHealth m_health;

        /** Last health check time. */
        private volatile long m_lastHealthCheck;

        /** Service dependencies. */
        private final Set<String> m_dependencies;

        /** Service metadata. */
        private final Map<String, String> m_metadata;

        /** Registration time. */
        private final long m_registrationTime;

        /**
         * Creates a new service info.
         *
         * @param name the service name
         * @param endpointUrl the service endpoint URL
         */
        public CmsServiceInfo(String name, String endpointUrl) {

            m_name = name;
            m_endpointUrl = endpointUrl;
            m_health = ServiceHealth.STARTING;
            m_lastHealthCheck = System.currentTimeMillis();
            m_dependencies = ConcurrentHashMap.newKeySet();
            m_metadata = new ConcurrentHashMap<>();
            m_registrationTime = System.currentTimeMillis();
        }

        /**
         * Returns the service name.
         * @return the service name
         */
        public String getName() {

            return m_name;
        }

        /**
         * Returns the endpoint URL.
         * @return the endpoint URL
         */
        public String getEndpointUrl() {

            return m_endpointUrl;
        }

        /**
         * Sets the endpoint URL.
         * @param url the endpoint URL
         */
        public void setEndpointUrl(String url) {

            m_endpointUrl = url;
        }

        /**
         * Returns the health status.
         * @return the health status
         */
        public ServiceHealth getHealth() {

            return m_health;
        }

        /**
         * Sets the health status.
         * @param health the health status
         */
        public void setHealth(ServiceHealth health) {

            m_health = health;
            m_lastHealthCheck = System.currentTimeMillis();
        }

        /**
         * Returns the last health check time.
         * @return the last health check time in milliseconds
         */
        public long getLastHealthCheck() {

            return m_lastHealthCheck;
        }

        /**
         * Returns the dependencies.
         * @return the set of dependency service names
         */
        public Set<String> getDependencies() {

            return Collections.unmodifiableSet(m_dependencies);
        }

        /**
         * Adds a dependency.
         * @param serviceName the dependency service name
         */
        public void addDependency(String serviceName) {

            m_dependencies.add(serviceName);
        }

        /**
         * Returns the metadata.
         * @return the metadata map
         */
        public Map<String, String> getMetadata() {

            return Collections.unmodifiableMap(m_metadata);
        }

        /**
         * Sets a metadata value.
         * @param key the key
         * @param value the value
         */
        public void setMetadata(String key, String value) {

            m_metadata.put(key, value);
        }

        /**
         * Returns the registration time.
         * @return the registration time in milliseconds
         */
        public long getRegistrationTime() {

            return m_registrationTime;
        }

        /**
         * Checks if the service is available for requests.
         * @return true if available
         */
        public boolean isAvailable() {

            return (m_health == ServiceHealth.HEALTHY) || (m_health == ServiceHealth.DEGRADED);
        }
    }

    /** Well-known service names. */
    public static final String SERVICE_AUTH = "authentication";

    /** Configuration service name. */
    public static final String SERVICE_CONFIG = "configuration";

    /** Event bus service name. */
    public static final String SERVICE_EVENTS = "events";

    /** Content delivery service name. */
    public static final String SERVICE_CONTENT = "content-delivery";

    /** GWT RPC service name. */
    public static final String SERVICE_GWT_RPC = "gwt-rpc";

    /** Workplace UI service name. */
    public static final String SERVICE_WORKPLACE = "workplace-ui";

    /** Error handling service name. */
    public static final String SERVICE_ERROR = "error-handling";

    /** API gateway service name. */
    public static final String SERVICE_GATEWAY = "api-gateway";

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsServiceRegistry.class);

    /** Singleton instance. */
    private static CmsServiceRegistry INSTANCE;

    /** Map of service name to service info. */
    private final Map<String, CmsServiceInfo> m_services;

    /**
     * Private constructor for singleton.
     */
    private CmsServiceRegistry() {

        m_services = new ConcurrentHashMap<>();
    }

    /**
     * Returns the singleton instance.
     *
     * @return the service registry instance
     */
    public static synchronized CmsServiceRegistry getInstance() {

        if (INSTANCE == null) {
            INSTANCE = new CmsServiceRegistry();
        }
        return INSTANCE;
    }

    /**
     * Registers a service with the registry.
     *
     * @param name the service name
     * @param endpointUrl the service endpoint URL
     * @return the service info for further configuration
     */
    public CmsServiceInfo register(String name, String endpointUrl) {

        CmsServiceInfo info = new CmsServiceInfo(name, endpointUrl);
        m_services.put(name, info);
        LOG.info("Service registered: " + name + " at " + endpointUrl);
        return info;
    }

    /**
     * Unregisters a service.
     *
     * @param name the service name
     */
    public void unregister(String name) {

        CmsServiceInfo info = m_services.remove(name);
        if (info != null) {
            info.setHealth(ServiceHealth.STOPPED);
            LOG.info("Service unregistered: " + name);
        }
    }

    /**
     * Looks up a service by name.
     *
     * @param name the service name
     * @return the service info, or null if not registered
     */
    public CmsServiceInfo lookup(String name) {

        return m_services.get(name);
    }

    /**
     * Looks up a service and checks that it is available.
     *
     * @param name the service name
     * @return the service info if available, or null
     */
    public CmsServiceInfo lookupAvailable(String name) {

        CmsServiceInfo info = m_services.get(name);
        if ((info != null) && info.isAvailable()) {
            return info;
        }
        return null;
    }

    /**
     * Updates the health status of a service.
     *
     * @param name the service name
     * @param health the new health status
     */
    public void updateHealth(String name, ServiceHealth health) {

        CmsServiceInfo info = m_services.get(name);
        if (info != null) {
            info.setHealth(health);
            if (LOG.isDebugEnabled()) {
                LOG.debug("Service " + name + " health updated to: " + health);
            }
        }
    }

    /**
     * Returns all registered service names.
     *
     * @return unmodifiable set of service names
     */
    public Set<String> getRegisteredServiceNames() {

        return Collections.unmodifiableSet(m_services.keySet());
    }

    /**
     * Returns all registered services.
     *
     * @return unmodifiable map of service name to service info
     */
    public Map<String, CmsServiceInfo> getAllServices() {

        return Collections.unmodifiableMap(m_services);
    }

    /**
     * Checks if all dependencies of a service are available.
     *
     * @param serviceName the service to check
     * @return true if all dependencies are available
     */
    public boolean areDependenciesMet(String serviceName) {

        CmsServiceInfo info = m_services.get(serviceName);
        if (info == null) {
            return false;
        }
        for (String dep : info.getDependencies()) {
            CmsServiceInfo depInfo = m_services.get(dep);
            if ((depInfo == null) || !depInfo.isAvailable()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns the count of healthy services.
     *
     * @return the count of healthy services
     */
    public int getHealthyServiceCount() {

        int count = 0;
        for (CmsServiceInfo info : m_services.values()) {
            if (info.getHealth() == ServiceHealth.HEALTHY) {
                count++;
            }
        }
        return count;
    }

    /**
     * Checks overall system health by verifying all registered services are available.
     *
     * @return true if all services are healthy or degraded
     */
    public boolean isSystemHealthy() {

        for (CmsServiceInfo info : m_services.values()) {
            if (!info.isAvailable()) {
                return false;
            }
        }
        return !m_services.isEmpty();
    }
}
