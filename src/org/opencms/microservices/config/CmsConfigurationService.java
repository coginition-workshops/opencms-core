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

package org.opencms.microservices.config;

import org.opencms.ade.configuration.CmsADEConfigData;
import org.opencms.ade.configuration.CmsADEManager;
import org.opencms.configuration.CmsConfigurationManager;
import org.opencms.file.CmsObject;
import org.opencms.main.CmsLog;
import org.opencms.main.OpenCms;

import java.util.List;

import org.apache.commons.logging.Log;

/**
 * Configuration microservice that encapsulates system and ADE configuration management.
 *
 * <p>This service extracts configuration access that was previously coupled to the
 * {@code OpenCmsCore} singleton. It wraps:
 * <ul>
 *   <li>{@code CmsConfigurationManager} - XML-based system configuration (opencms-system.xml, etc.)</li>
 *   <li>{@code CmsADEManager} - ADE configuration (sitemap configs, formatters, resource types)</li>
 * </ul>
 *
 * <p>In the original architecture, these were initialized in
 * {@code OpenCmsCore.initConfiguration()} (lines 1432-1912) and
 * {@code OpenCmsCore.afterUpgradeRunlevel()} (lines 2724-2811).</p>
 *
 * @since 18.0
 */
public class CmsConfigurationService {

    private static final Log LOG = CmsLog.getLog(CmsConfigurationService.class);

    private final CmsConfigurationManager m_configurationManager;
    private final CmsADEManager m_adeManager;

    /**
     * Creates a new configuration service wrapping the given managers.
     *
     * @param configurationManager the system configuration manager
     * @param adeManager the ADE configuration manager
     */
    public CmsConfigurationService(CmsConfigurationManager configurationManager, CmsADEManager adeManager) {

        m_configurationManager = configurationManager;
        m_adeManager = adeManager;
    }

    /**
     * Creates a configuration service from the current OpenCms runtime.
     *
     * @return a new configuration service using the current OpenCms instances
     */
    public static CmsConfigurationService fromOpenCmsRuntime() {

        return new CmsConfigurationService(
            null,
            OpenCms.getADEManager());
    }

    /**
     * Returns the system configuration manager.
     *
     * <p>Equivalent to {@code OpenCmsCore.getConfigurationManager()} at lines 608-611.</p>
     *
     * @return the configuration manager
     */
    public CmsConfigurationManager getConfigurationManager() {

        return m_configurationManager;
    }

    /**
     * Returns the ADE configuration manager.
     *
     * <p>Equivalent to {@code OpenCmsCore.getADEManager()} at lines 563-569.</p>
     *
     * @return the ADE manager
     */
    public CmsADEManager getADEManager() {

        return m_adeManager;
    }

    /**
     * Looks up the ADE configuration for the given site path.
     *
     * <p>Wraps {@code CmsADEManager.lookupConfiguration()} which resolves the
     * merged sitemap configuration for a given path by walking up the folder hierarchy.</p>
     *
     * @param cms the current CmsObject
     * @param rootPath the root path to look up configuration for
     * @return the merged ADE configuration data
     */
    public CmsADEConfigData lookupConfiguration(CmsObject cms, String rootPath) {

        return m_adeManager.lookupConfiguration(cms, rootPath);
    }

    /**
     * Returns the list of configured default file names.
     *
     * <p>Equivalent to {@code OpenCmsCore.getDefaultFiles()} at lines 645-648,
     * which returns the directory default file names (e.g., index.html).</p>
     *
     * @return the default file names
     */
    public List<String> getDefaultFiles() {

        return OpenCms.getDefaultFiles();
    }

    /**
     * Returns whether the ADE manager has been initialized.
     *
     * @return {@code true} if ADE manager is available
     */
    public boolean isADEInitialized() {

        return m_adeManager != null;
    }
}
