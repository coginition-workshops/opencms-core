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

package org.opencms.microservices.event;

import org.opencms.main.CmsEvent;
import org.opencms.main.CmsEventManager;
import org.opencms.main.CmsLog;
import org.opencms.main.I_CmsEventListener;
import org.opencms.main.OpenCms;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;

import org.apache.commons.logging.Log;

/**
 * Distributed event bus service that replaces the in-process {@code CmsEventManager}.
 *
 * <p>The original {@code CmsEventManager} (see {@code CmsEventManager.java}) uses an in-memory
 * map of event listeners that only works within a single JVM. This service provides a
 * distributed-capable wrapper that:
 * <ul>
 *   <li>Maintains backward compatibility with the {@code I_CmsEventListener} interface</li>
 *   <li>Adds topic-based pub/sub semantics for cross-service communication</li>
 *   <li>Supports both local (in-process) and distributed event delivery</li>
 * </ul>
 *
 * <p>In the original architecture, events were fired via {@code OpenCms.fireCmsEvent()} which
 * delegated to {@code CmsEventManager.fireEvent()}. This service preserves that behavior
 * while adding distributed messaging capabilities.</p>
 *
 * @since 18.0
 */
public class CmsEventBusService {

    /**
     * Callback interface for topic-based event subscribers.
     *
     * <p>This extends beyond the original {@code I_CmsEventListener} by allowing
     * subscribers to register for named topics rather than integer event types.</p>
     */
    @FunctionalInterface
    public interface I_CmsTopicSubscriber {

        /**
         * Called when a message is published to the subscribed topic.
         *
         * @param topic the topic name
         * @param eventData the event data
         */
        void onMessage(String topic, Map<String, Object> eventData);
    }

    private static final Log LOG = CmsLog.getLog(CmsEventBusService.class);

    private final CmsEventManager m_localEventManager;
    private final Map<String, List<I_CmsTopicSubscriber>> m_topicSubscribers;

    /**
     * Creates a new event bus service wrapping the given local event manager.
     *
     * <p>The local event manager handles in-process event delivery exactly as the original
     * {@code CmsEventManager} does. The topic subscriber map enables cross-service messaging.</p>
     *
     * @param localEventManager the local event manager for backward-compatible event delivery
     */
    public CmsEventBusService(CmsEventManager localEventManager) {

        m_localEventManager = localEventManager;
        m_topicSubscribers = new ConcurrentHashMap<>();
    }

    /**
     * Creates an event bus service from the current OpenCms runtime.
     *
     * @return a new event bus service using the current OpenCms event manager
     */
    public static CmsEventBusService fromOpenCmsRuntime() {

        return new CmsEventBusService(OpenCms.getEventManager());
    }

    /**
     * Fires a CmsEvent to all registered local listeners.
     *
     * <p>Equivalent to {@code CmsEventManager.fireEvent(CmsEvent)} at lines 134-138.
     * This preserves the original behavior of notifying both type-specific listeners
     * and listeners registered for all events.</p>
     *
     * @param event the event to fire
     */
    public void fireEvent(CmsEvent event) {

        m_localEventManager.fireEvent(event);
    }

    /**
     * Fires a CmsEvent with the given type and no additional data.
     *
     * <p>Equivalent to {@code CmsEventManager.fireEvent(int)} at lines 145-148.</p>
     *
     * @param type the event type
     */
    public void fireEvent(int type) {

        m_localEventManager.fireEvent(type);
    }

    /**
     * Fires a CmsEvent with the given type and data.
     *
     * <p>Equivalent to {@code CmsEventManager.fireEvent(int, Map)} at lines 156-159.</p>
     *
     * @param type the event type
     * @param data the event data
     */
    public void fireEvent(int type, Map<String, Object> data) {

        m_localEventManager.fireEvent(type, data);
    }

    /**
     * Adds a local event listener for all event types.
     *
     * <p>Equivalent to {@code CmsEventManager.addCmsEventListener(I_CmsEventListener)}
     * at lines 95-98.</p>
     *
     * @param listener the listener to add
     */
    public void addCmsEventListener(I_CmsEventListener listener) {

        m_localEventManager.addCmsEventListener(listener);
    }

    /**
     * Adds a local event listener for specific event types.
     *
     * <p>Equivalent to {@code CmsEventManager.addCmsEventListener(I_CmsEventListener, int[])}
     * at lines 106-127.</p>
     *
     * @param listener the listener to add
     * @param eventTypes the event types to listen for
     */
    public void addCmsEventListener(I_CmsEventListener listener, int[] eventTypes) {

        m_localEventManager.addCmsEventListener(listener, eventTypes);
    }

    /**
     * Removes a local event listener.
     *
     * <p>Equivalent to {@code CmsEventManager.removeCmsEventListener(I_CmsEventListener)}
     * at lines 166-175.</p>
     *
     * @param listener the listener to remove
     */
    public void removeCmsEventListener(I_CmsEventListener listener) {

        m_localEventManager.removeCmsEventListener(listener);
    }

    /**
     * Subscribes to a named topic for distributed event delivery.
     *
     * <p>This is a new capability not present in the original {@code CmsEventManager}.
     * It enables cross-service communication in the microservices architecture.</p>
     *
     * @param topic the topic name to subscribe to
     * @param subscriber the subscriber callback
     */
    public void subscribe(String topic, I_CmsTopicSubscriber subscriber) {

        m_topicSubscribers.computeIfAbsent(topic, k -> new CopyOnWriteArrayList<>()).add(subscriber);
    }

    /**
     * Unsubscribes from a named topic.
     *
     * @param topic the topic name
     * @param subscriber the subscriber to remove
     */
    public void unsubscribe(String topic, I_CmsTopicSubscriber subscriber) {

        List<I_CmsTopicSubscriber> subscribers = m_topicSubscribers.get(topic);
        if (subscribers != null) {
            subscribers.remove(subscriber);
        }
    }

    /**
     * Publishes a message to a named topic, notifying all subscribers.
     *
     * <p>This enables cross-service communication. In the distributed deployment,
     * this would be backed by a message broker (e.g., Kafka, RabbitMQ).
     * In the current implementation, it delivers messages in-process.</p>
     *
     * @param topic the topic to publish to
     * @param eventData the event data to publish
     */
    public void publish(String topic, Map<String, Object> eventData) {

        List<I_CmsTopicSubscriber> subscribers = m_topicSubscribers.get(topic);
        if (subscribers != null) {
            for (I_CmsTopicSubscriber subscriber : subscribers) {
                try {
                    subscriber.onMessage(topic, eventData);
                } catch (Throwable t) {
                    LOG.error("Error delivering message to topic subscriber on topic '" + topic + "'", t);
                }
            }
        }
    }

    /**
     * Returns the underlying local event manager.
     *
     * <p>Provided for backward compatibility with code that directly
     * accesses the {@code CmsEventManager}.</p>
     *
     * @return the local event manager
     */
    public CmsEventManager getLocalEventManager() {

        return m_localEventManager;
    }
}
