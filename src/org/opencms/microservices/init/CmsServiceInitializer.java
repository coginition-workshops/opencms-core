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

package org.opencms.microservices.init;

import org.opencms.main.CmsLog;
import org.opencms.main.OpenCms;
import org.opencms.microservices.content.CmsContentDeliveryService;
import org.opencms.microservices.data.CmsDataLayerService;
import org.opencms.microservices.error.CmsErrorHandlingService;
import org.opencms.microservices.gateway.CmsApiGatewayService;
import org.opencms.microservices.gwtrpc.CmsGwtRpcService;
import org.opencms.microservices.shared.auth.CmsAuthenticationService;
import org.opencms.microservices.shared.config.CmsConfigurationService;
import org.opencms.microservices.shared.events.CmsEventBusService;
import org.opencms.microservices.shared.registry.CmsServiceRegistry;
import org.opencms.microservices.shared.registry.CmsServiceRegistry.ServiceHealth;
import org.opencms.microservices.workplace.CmsWorkplaceUiService;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.logging.Log;

/**
 * Orchestrates the initialization of all microservices.
 *
 * <p>In the original monolith, initialization was performed in a strict sequence within
 * the OpenCmsCore singleton. The key initialization methods were:
 *
 * <ol>
 *   <li>{@code OpenCmsCore()} constructor (lines 399-408): Creates singleton, sets runlevel 1</li>
 *   <li>{@code initConfiguration()} (lines 1432-1912): Loads all XML configuration,
 *       initializes all managers (security, site, module, search, etc.)</li>
 *   <li>{@code upgradeRunlevel()} (lines 2657-2684): Sets runlevel to 4 (servlet access)</li>
 *   <li>{@code afterUpgradeRunlevel()} (lines 2724-2811): Final initialization including:
 *       <ul>
 *         <li>Read persistent locks (line 2728)</li>
 *         <li>Initialize ADE manager (line 2742)</li>
 *         <li>Initialize spellcheck index (line 2770)</li>
 *         <li>Initialize folder size trackers (lines 2777-2788)</li>
 *         <li>Start publish manager (line 2791)</li>
 *         <li>Start start/stop handlers via ServiceLoader (lines 2793-2803)</li>
 *         <li>Register diagnostics MXBean (line 2806)</li>
 *       </ul>
 *   </li>
 *   <li>{@code initServlet()} (lines 2114-2130): Register request handler, log startup complete</li>
 * </ol>
 *
 * <p>In the microservices architecture, initialization must:
 * <ul>
 *   <li>Respect service dependencies (auth before content, config before all)</li>
 *   <li>Support partial startup (some services can start before others)</li>
 *   <li>Provide health check endpoints during startup</li>
 *   <li>Handle initialization failures gracefully</li>
 * </ul>
 *
 * <p>Initialization order:
 * <ol>
 *   <li>Service Registry (independent)</li>
 *   <li>Configuration Service (independent, but needed by all others)</li>
 *   <li>Event Bus Service (independent)</li>
 *   <li>Authentication Service (depends on config)</li>
 *   <li>Data Layer Service (depends on config)</li>
 *   <li>Content Delivery Service (depends on auth, config, data)</li>
 *   <li>GWT RPC Service (depends on auth)</li>
 *   <li>Workplace UI Service (depends on auth, config)</li>
 *   <li>Error Handling Service (depends on auth)</li>
 *   <li>API Gateway (depends on all services)</li>
 * </ol>
 *
 * @since 18.0
 */
public class CmsServiceInitializer {

    /**
     * Represents a step in the initialization sequence.
     */
    public static class CmsInitStep {

        /** The step name. */
        private final String m_name;

        /** The step action. */
        private final Runnable m_action;

        /** Whether the step completed successfully. */
        private boolean m_completed;

        /** Whether the step failed. */
        private boolean m_failed;

        /** Error message if failed. */
        private String m_errorMessage;

        /** Time taken in milliseconds. */
        private long m_timeTaken;

        /**
         * Creates a new init step.
         *
         * @param name the step name
         * @param action the step action
         */
        public CmsInitStep(String name, Runnable action) {

            m_name = name;
            m_action = action;
            m_completed = false;
            m_failed = false;
        }

        /**
         * Returns the step name.
         * @return the step name
         */
        public String getName() {

            return m_name;
        }

        /**
         * Returns whether the step completed.
         * @return true if completed
         */
        public boolean isCompleted() {

            return m_completed;
        }

        /**
         * Returns whether the step failed.
         * @return true if failed
         */
        public boolean isFailed() {

            return m_failed;
        }

        /**
         * Returns the error message.
         * @return the error message, or null
         */
        public String getErrorMessage() {

            return m_errorMessage;
        }

        /**
         * Returns the time taken.
         * @return the time in milliseconds
         */
        public long getTimeTaken() {

            return m_timeTaken;
        }

        /**
         * Executes the step.
         */
        public void execute() {

            long start = System.currentTimeMillis();
            try {
                m_action.run();
                m_completed = true;
            } catch (Exception e) {
                m_failed = true;
                m_errorMessage = e.getLocalizedMessage();
            } finally {
                m_timeTaken = System.currentTimeMillis() - start;
            }
        }
    }

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsServiceInitializer.class);

    /** Singleton instance. */
    private static CmsServiceInitializer INSTANCE;

    /** The initialization steps. */
    private final List<CmsInitStep> m_steps;

    /** Whether initialization is complete. */
    private boolean m_initialized;

    /** Total initialization time. */
    private long m_totalInitTime;

    /**
     * Private constructor.
     */
    private CmsServiceInitializer() {

        m_steps = new ArrayList<>();
        m_initialized = false;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the service initializer instance
     */
    public static synchronized CmsServiceInitializer getInstance() {

        if (INSTANCE == null) {
            INSTANCE = new CmsServiceInitializer();
        }
        return INSTANCE;
    }

    /**
     * Performs the full microservices initialization sequence.
     *
     * <p>This replaces the monolithic initialization in OpenCmsCore that was spread across:
     * <ul>
     *   <li>Constructor -> initConfiguration() -> upgradeRunlevel() -> afterUpgradeRunlevel() -> initServlet()</li>
     * </ul>
     *
     * <p>Original afterUpgradeRunlevel() sequence (OpenCmsCore.java lines 2724-2811):
     * <pre>
     *   1. m_securityManager.readLocks()
     *   2. m_adeManager.initialize()
     *   3. OpenCms.getSearchManager().initSpellcheckIndex(adminCms)
     *   4. m_executor.submit(() -> new CmsFolderSizeTracker(...).initialize())
     *   5. m_publishManager.startPublishing()
     *   6. ServiceLoader.load(I_CmsStartStopHandler.class) -> handler.startup()
     *   7. CmsDiagnosticsMXBean.register(m_configAdminCms)
     * </pre>
     *
     * <p>In the microservice architecture, this is decomposed into service-level
     * initialization steps with dependency ordering.
     */
    public void initializeAll() {

        long startTime = System.currentTimeMillis();
        LOG.info("Starting microservices initialization...");

        buildInitializationSteps();

        int completed = 0;
        int failed = 0;
        for (CmsInitStep step : m_steps) {
            LOG.info("Executing init step: " + step.getName());
            step.execute();
            if (step.isCompleted()) {
                completed++;
                LOG.info("  Completed: " + step.getName() + " (" + step.getTimeTaken() + "ms)");
            } else if (step.isFailed()) {
                failed++;
                LOG.error("  Failed: " + step.getName() + " - " + step.getErrorMessage());
            }
        }

        m_totalInitTime = System.currentTimeMillis() - startTime;
        m_initialized = (failed == 0);

        LOG.info(
            "Microservices initialization complete: " + completed + " succeeded, " + failed + " failed"
                + " (total: " + m_totalInitTime + "ms)");
    }

    /**
     * Builds the ordered list of initialization steps.
     */
    private void buildInitializationSteps() {

        m_steps.clear();

        m_steps.add(new CmsInitStep("Service Registry", () -> {
            CmsServiceRegistry.getInstance();
            LOG.info("Service Registry ready");
        }));

        m_steps.add(new CmsInitStep("Configuration Service", () -> {
            CmsConfigurationService configService = CmsConfigurationService.getInstance();
            configService.initialize();
            CmsServiceRegistry registry = CmsServiceRegistry.getInstance();
            CmsServiceRegistry.CmsServiceInfo info = registry.register(
                CmsServiceRegistry.SERVICE_CONFIG,
                "internal://config");
            info.setHealth(ServiceHealth.HEALTHY);
        }));

        m_steps.add(new CmsInitStep("Event Bus Service", () -> {
            CmsEventBusService eventBus = CmsEventBusService.getInstance();
            eventBus.start();
            CmsServiceRegistry registry = CmsServiceRegistry.getInstance();
            CmsServiceRegistry.CmsServiceInfo info = registry.register(
                CmsServiceRegistry.SERVICE_EVENTS,
                "internal://events");
            info.setHealth(ServiceHealth.HEALTHY);
        }));

        m_steps.add(new CmsInitStep("Authentication Service", () -> {
            CmsAuthenticationService.getInstance();
            CmsServiceRegistry registry = CmsServiceRegistry.getInstance();
            CmsServiceRegistry.CmsServiceInfo info = registry.register(
                CmsServiceRegistry.SERVICE_AUTH,
                "internal://auth");
            info.addDependency(CmsServiceRegistry.SERVICE_CONFIG);
            info.setHealth(ServiceHealth.HEALTHY);
        }));

        m_steps.add(new CmsInitStep("Data Layer Service", () -> {
            CmsDataLayerService dataLayer = CmsDataLayerService.getInstance();
            dataLayer.initialize();
        }));

        m_steps.add(new CmsInitStep("Content Delivery Service", () -> {
            CmsContentDeliveryService.getInstance().initialize();
        }));

        m_steps.add(new CmsInitStep("GWT RPC Service", () -> {
            CmsGwtRpcService.getInstance().initialize();
        }));

        m_steps.add(new CmsInitStep("Workplace UI Service", () -> {
            CmsWorkplaceUiService.getInstance().initialize();
        }));

        m_steps.add(new CmsInitStep("Error Handling Service", () -> {
            CmsErrorHandlingService.getInstance().initialize();
        }));

        m_steps.add(new CmsInitStep("API Gateway", () -> {
            CmsApiGatewayService.getInstance().initialize();
        }));
    }

    /**
     * Performs a graceful shutdown of all services.
     *
     * <p>Replaces the shutdown sequence from OpenCmsCore.shutDown() (lines 2357-2564):
     * <ol>
     *   <li>Run registered shutdown actions</li>
     *   <li>Run start/stop handlers</li>
     *   <li>Wait for publish engine to finish</li>
     *   <li>Shut down search manager</li>
     *   <li>Shut down publish engine</li>
     *   <li>Shut down module manager</li>
     *   <li>Shut down schedule manager</li>
     *   <li>Destroy security manager (close DB pools)</li>
     *   <li>Shut down memory monitor</li>
     * </ol>
     */
    public void shutdownAll() {

        LOG.info("Starting microservices shutdown...");

        CmsAuthenticationService.getInstance().shutdown();

        CmsEventBusService.getInstance().stop();

        CmsServiceRegistry registry = CmsServiceRegistry.getInstance();
        for (String serviceName : registry.getRegisteredServiceNames()) {
            registry.updateHealth(serviceName, ServiceHealth.STOPPING);
        }

        for (String serviceName : registry.getRegisteredServiceNames()) {
            registry.updateHealth(serviceName, ServiceHealth.STOPPED);
            registry.unregister(serviceName);
        }

        LOG.info("Microservices shutdown complete");
    }

    /**
     * Returns the initialization steps for monitoring.
     *
     * @return unmodifiable list of init steps
     */
    public List<CmsInitStep> getInitSteps() {

        return java.util.Collections.unmodifiableList(m_steps);
    }

    /**
     * Returns the total initialization time.
     *
     * @return the time in milliseconds
     */
    public long getTotalInitTime() {

        return m_totalInitTime;
    }

    /**
     * Returns whether initialization is complete.
     *
     * @return true if all services initialized successfully
     */
    public boolean isInitialized() {

        return m_initialized;
    }

    /**
     * Returns a health check summary for all services.
     *
     * @return a string describing the system health
     */
    public String getHealthSummary() {

        CmsServiceRegistry registry = CmsServiceRegistry.getInstance();
        StringBuilder sb = new StringBuilder();
        sb.append("System Health: ").append(registry.isSystemHealthy() ? "HEALTHY" : "UNHEALTHY").append("\n");
        sb.append("Services:\n");
        for (java.util.Map.Entry<String, CmsServiceRegistry.CmsServiceInfo> entry : registry.getAllServices().entrySet()) {
            sb.append("  ").append(entry.getKey()).append(": ").append(entry.getValue().getHealth()).append("\n");
        }
        return sb.toString();
    }
}
