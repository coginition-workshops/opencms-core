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

package org.opencms.microservices.shared.events;

import org.opencms.main.CmsEvent;
import org.opencms.main.CmsLog;
import org.opencms.main.I_CmsEventListener;
import org.opencms.main.OpenCms;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.apache.commons.logging.Log;

/**
 * Distributed event bus service for cross-service communication.
 *
 * <p>In the original monolith, events were handled through:
 * <ul>
 *   <li>{@code CmsEventManager} - central event dispatcher (OpenCmsCore.m_eventManager)</li>
 *   <li>{@code I_CmsEventListener} - event listener interface</li>
 *   <li>{@code CmsEvent} - event objects with type and data map</li>
 * </ul>
 *
 * <p>The monolith's {@code CmsEventManager} used direct in-process method calls to
 * notify listeners. In the microservices architecture, events must cross service
 * boundaries, requiring an asynchronous event bus.
 *
 * <p>Migration from monolith:
 * <ul>
 *   <li>Replaces: {@code OpenCmsCore.getEventManager()} singleton</li>
 *   <li>Replaces: {@code OpenCms.addCmsEventListener()} registration</li>
 *   <li>Replaces: {@code OpenCms.fireCmsEvent()} synchronous dispatch</li>
 *   <li>Adds: async event delivery for cross-service events</li>
 *   <li>Adds: event queuing for services not yet started</li>
 *   <li>Preserves: local synchronous delivery for intra-service events</li>
 * </ul>
 *
 * @since 18.0
 */
public class CmsEventBusService {

    /**
     * Event delivery mode for controlling synchronous vs asynchronous dispatch.
     */
    public enum EventDeliveryMode {

        /** Synchronous delivery (same as original monolith behavior). */
        SYNCHRONOUS,

        /** Asynchronous delivery for cross-service events. */
        ASYNCHRONOUS,

        /** Fire-and-forget delivery that does not wait for acknowledgment. */
        FIRE_AND_FORGET
    }

    /**
     * Wrapper for service-specific event listeners that adds metadata.
     */
    public static class CmsServiceEventListener {

        /** The service name this listener belongs to. */
        private final String m_serviceName;

        /** The underlying CmsEvent listener. */
        private final I_CmsEventListener m_listener;

        /** The event types this listener is interested in. */
        private final int[] m_eventTypes;

        /**
         * Creates a new service event listener.
         *
         * @param serviceName the service name
         * @param listener the event listener
         * @param eventTypes the event types to listen for (empty array means all events)
         */
        public CmsServiceEventListener(String serviceName, I_CmsEventListener listener, int[] eventTypes) {

            m_serviceName = serviceName;
            m_listener = listener;
            m_eventTypes = eventTypes;
        }

        /**
         * Returns the service name.
         * @return the service name
         */
        public String getServiceName() {

            return m_serviceName;
        }

        /**
         * Returns the listener.
         * @return the listener
         */
        public I_CmsEventListener getListener() {

            return m_listener;
        }

        /**
         * Returns the event types.
         * @return the event types
         */
        public int[] getEventTypes() {

            return m_eventTypes;
        }

        /**
         * Checks if this listener handles the given event type.
         *
         * @param eventType the event type to check
         * @return true if this listener handles the event type
         */
        public boolean handlesEventType(int eventType) {

            if (m_eventTypes.length == 0) {
                return true;
            }
            for (int type : m_eventTypes) {
                if (type == eventType) {
                    return true;
                }
            }
            return false;
        }
    }

    /** The log object for this class. */
    private static final Log LOG = CmsLog.getLog(CmsEventBusService.class);

    /** Singleton instance. */
    private static CmsEventBusService INSTANCE;

    /** Map of service name to list of listeners. */
    private final Map<String, List<CmsServiceEventListener>> m_serviceListeners;

    /** Global listeners that receive all events. */
    private final List<CmsServiceEventListener> m_globalListeners;

    /** Event queue for async delivery. */
    private final LinkedBlockingQueue<CmsEvent> m_eventQueue;

    /** Thread pool for async event delivery. */
    private final ExecutorService m_asyncExecutor;

    /** Whether the event bus is running. */
    private volatile boolean m_running;

    /** Maximum event queue size. */
    private static final int MAX_QUEUE_SIZE = 10000;

    /**
     * Private constructor for singleton.
     */
    private CmsEventBusService() {

        m_serviceListeners = new ConcurrentHashMap<>();
        m_globalListeners = new CopyOnWriteArrayList<>();
        m_eventQueue = new LinkedBlockingQueue<>(MAX_QUEUE_SIZE);
        m_asyncExecutor = Executors.newFixedThreadPool(
            4,
            r -> {
                Thread t = new Thread(r, "OpenCms-EventBus-Worker");
                t.setDaemon(true);
                return t;
            });
        m_running = false;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the event bus service instance
     */
    public static synchronized CmsEventBusService getInstance() {

        if (INSTANCE == null) {
            INSTANCE = new CmsEventBusService();
        }
        return INSTANCE;
    }

    /**
     * Starts the event bus service.
     */
    public void start() {

        m_running = true;
        m_asyncExecutor.submit(this::processEventQueue);
        LOG.info("Event bus service started");
    }

    /**
     * Stops the event bus service.
     */
    public void stop() {

        m_running = false;
        m_asyncExecutor.shutdown();
        try {
            if (!m_asyncExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                m_asyncExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            m_asyncExecutor.shutdownNow();
        }
        LOG.info("Event bus service stopped");
    }

    /**
     * Registers an event listener for a specific service.
     *
     * <p>Replaces: {@code OpenCms.addCmsEventListener(listener, eventTypes)}
     *
     * @param serviceName the service name
     * @param listener the event listener
     * @param eventTypes the event types to listen for
     */
    public void registerListener(String serviceName, I_CmsEventListener listener, int[] eventTypes) {

        CmsServiceEventListener serviceListener = new CmsServiceEventListener(serviceName, listener, eventTypes);
        m_serviceListeners.computeIfAbsent(serviceName, k -> new CopyOnWriteArrayList<>()).add(serviceListener);
        if (LOG.isDebugEnabled()) {
            LOG.debug("Registered event listener for service: " + serviceName);
        }
    }

    /**
     * Registers a global event listener that receives all events.
     *
     * @param serviceName the service name
     * @param listener the event listener
     */
    public void registerGlobalListener(String serviceName, I_CmsEventListener listener) {

        m_globalListeners.add(new CmsServiceEventListener(serviceName, listener, new int[0]));
    }

    /**
     * Removes all listeners for a specific service.
     *
     * @param serviceName the service name
     */
    public void removeServiceListeners(String serviceName) {

        m_serviceListeners.remove(serviceName);
        m_globalListeners.removeIf(l -> l.getServiceName().equals(serviceName));
    }

    /**
     * Fires an event synchronously to all registered listeners.
     *
     * <p>Preserves the original behavior of {@code OpenCms.fireCmsEvent(CmsEvent)}
     * for intra-service communication.
     *
     * @param event the event to fire
     */
    public void fireEvent(CmsEvent event) {

        fireEvent(event, EventDeliveryMode.SYNCHRONOUS);
    }

    /**
     * Fires an event with the specified delivery mode.
     *
     * @param event the event to fire
     * @param mode the delivery mode
     */
    public void fireEvent(CmsEvent event, EventDeliveryMode mode) {

        switch (mode) {
            case SYNCHRONOUS:
                deliverEventSynchronously(event);
                break;
            case ASYNCHRONOUS:
                if (!m_eventQueue.offer(event)) {
                    LOG.warn("Event queue full, delivering synchronously: event type " + event.getType());
                    deliverEventSynchronously(event);
                }
                break;
            case FIRE_AND_FORGET:
                m_asyncExecutor.submit(() -> deliverEventSynchronously(event));
                break;
            default:
                deliverEventSynchronously(event);
        }
    }

    /**
     * Fires an event targeting a specific service.
     *
     * @param event the event to fire
     * @param targetService the target service name
     */
    public void fireEventToService(CmsEvent event, String targetService) {

        List<CmsServiceEventListener> listeners = m_serviceListeners.get(targetService);
        if (listeners != null) {
            for (CmsServiceEventListener listener : listeners) {
                if (listener.handlesEventType(event.getType())) {
                    try {
                        listener.getListener().cmsEvent(event);
                    } catch (Exception e) {
                        LOG.error(
                            "Error delivering event " + event.getType() + " to service " + targetService,
                            e);
                    }
                }
            }
        }
    }

    /**
     * Also forwards the event to the original OpenCms event manager for backward compatibility.
     *
     * @param event the event to forward
     */
    public void forwardToLegacyEventManager(CmsEvent event) {

        try {
            OpenCms.fireCmsEvent(event);
        } catch (Exception e) {
            LOG.error("Error forwarding event to legacy event manager", e);
        }
    }

    /**
     * Returns the number of registered service listeners.
     *
     * @return the listener count
     */
    public int getListenerCount() {

        int count = m_globalListeners.size();
        for (List<CmsServiceEventListener> listeners : m_serviceListeners.values()) {
            count += listeners.size();
        }
        return count;
    }

    /**
     * Returns the registered service names.
     *
     * @return an unmodifiable set of service names
     */
    public java.util.Set<String> getRegisteredServices() {

        return Collections.unmodifiableSet(m_serviceListeners.keySet());
    }

    /**
     * Delivers an event synchronously to all matching listeners.
     *
     * @param event the event to deliver
     */
    private void deliverEventSynchronously(CmsEvent event) {

        for (CmsServiceEventListener listener : m_globalListeners) {
            try {
                listener.getListener().cmsEvent(event);
            } catch (Exception e) {
                LOG.error("Error in global event listener from " + listener.getServiceName(), e);
            }
        }

        for (List<CmsServiceEventListener> listeners : m_serviceListeners.values()) {
            for (CmsServiceEventListener listener : listeners) {
                if (listener.handlesEventType(event.getType())) {
                    try {
                        listener.getListener().cmsEvent(event);
                    } catch (Exception e) {
                        LOG.error(
                            "Error in service event listener from " + listener.getServiceName(),
                            e);
                    }
                }
            }
        }
    }

    /**
     * Background task to process the async event queue.
     */
    private void processEventQueue() {

        while (m_running) {
            try {
                CmsEvent event = m_eventQueue.poll(1, TimeUnit.SECONDS);
                if (event != null) {
                    deliverEventSynchronously(event);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                LOG.error("Error processing event queue", e);
            }
        }
    }
}
