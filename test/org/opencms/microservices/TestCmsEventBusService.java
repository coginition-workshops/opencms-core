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

package org.opencms.microservices;

import org.opencms.main.CmsEvent;
import org.opencms.main.CmsEventManager;
import org.opencms.main.I_CmsEventListener;
import org.opencms.microservices.event.CmsEventBusService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import junit.framework.TestCase;

/**
 * Tests for {@link CmsEventBusService} verifying functional equivalence with
 * the original {@code CmsEventManager} while adding distributed messaging capabilities.
 *
 * <p>Validates:
 * <ul>
 *   <li>Local event delivery matches CmsEventManager behavior</li>
 *   <li>Event listener registration and removal</li>
 *   <li>Topic-based pub/sub for cross-service communication</li>
 *   <li>Error isolation in event handlers</li>
 * </ul>
 */
public class TestCmsEventBusService extends TestCase {

    private CmsEventBusService m_eventBus;

    @Override
    protected void setUp() {

        m_eventBus = new CmsEventBusService(new CmsEventManager());
    }

    /**
     * Tests that local event listeners receive events,
     * matching CmsEventManager.fireEvent() at lines 134-138.
     */
    public void testLocalEventDelivery() {

        final AtomicInteger eventCount = new AtomicInteger(0);
        I_CmsEventListener listener = new I_CmsEventListener() {

            @Override
            public void cmsEvent(CmsEvent event) {

                eventCount.incrementAndGet();
            }
        };
        m_eventBus.addCmsEventListener(listener, new int[]{42});
        m_eventBus.fireEvent(42);
        assertEquals("Listener should receive exactly one event", 1, eventCount.get());
    }

    /**
     * Tests that listeners registered for specific types only receive those types,
     * matching CmsEventManager.addCmsEventListener(listener, eventTypes) at lines 106-127.
     */
    public void testEventTypeFiltering() {

        final List<Integer> receivedTypes = new ArrayList<>();
        I_CmsEventListener listener = new I_CmsEventListener() {

            @Override
            public void cmsEvent(CmsEvent event) {

                receivedTypes.add(Integer.valueOf(event.getType()));
            }
        };
        m_eventBus.addCmsEventListener(listener, new int[]{10, 20});
        m_eventBus.fireEvent(10);
        m_eventBus.fireEvent(15);
        m_eventBus.fireEvent(20);
        assertEquals("Should receive exactly 2 events", 2, receivedTypes.size());
        assertEquals("First event type should be 10", Integer.valueOf(10), receivedTypes.get(0));
        assertEquals("Second event type should be 20", Integer.valueOf(20), receivedTypes.get(1));
    }

    /**
     * Tests that listeners registered for all events receive all fired events,
     * matching CmsEventManager.addCmsEventListener(listener) with null eventTypes.
     */
    public void testAllEventsListener() {

        final AtomicInteger eventCount = new AtomicInteger(0);
        I_CmsEventListener listener = new I_CmsEventListener() {

            @Override
            public void cmsEvent(CmsEvent event) {

                eventCount.incrementAndGet();
            }
        };
        m_eventBus.addCmsEventListener(listener);
        m_eventBus.fireEvent(1);
        m_eventBus.fireEvent(2);
        m_eventBus.fireEvent(3);
        assertEquals("All-events listener should receive 3 events", 3, eventCount.get());
    }

    /**
     * Tests event listener removal,
     * matching CmsEventManager.removeCmsEventListener() at lines 166-175.
     */
    public void testListenerRemoval() {

        final AtomicInteger eventCount = new AtomicInteger(0);
        I_CmsEventListener listener = new I_CmsEventListener() {

            @Override
            public void cmsEvent(CmsEvent event) {

                eventCount.incrementAndGet();
            }
        };
        m_eventBus.addCmsEventListener(listener, new int[]{42});
        m_eventBus.fireEvent(42);
        assertEquals("Before removal, should receive 1 event", 1, eventCount.get());
        m_eventBus.removeCmsEventListener(listener);
        m_eventBus.fireEvent(42);
        assertEquals("After removal, should still be 1 event", 1, eventCount.get());
    }

    /**
     * Tests event data delivery,
     * matching CmsEventManager.fireEvent(int, Map) at lines 156-159.
     */
    public void testEventDataDelivery() {

        final List<Map<String, Object>> receivedData = new ArrayList<>();
        I_CmsEventListener listener = new I_CmsEventListener() {

            @Override
            public void cmsEvent(CmsEvent event) {

                receivedData.add(event.getData());
            }
        };
        m_eventBus.addCmsEventListener(listener, new int[]{42});
        Map<String, Object> data = new HashMap<>();
        data.put("key1", "value1");
        data.put("key2", Integer.valueOf(123));
        m_eventBus.fireEvent(42, data);
        assertEquals("Should have received 1 event", 1, receivedData.size());
        assertEquals("Data should contain key1", "value1", receivedData.get(0).get("key1"));
        assertEquals("Data should contain key2", Integer.valueOf(123), receivedData.get(0).get("key2"));
    }

    /**
     * Tests topic-based publish/subscribe for distributed messaging.
     */
    public void testTopicSubscribeAndPublish() {

        final List<String> receivedTopics = new ArrayList<>();
        final List<Map<String, Object>> receivedData = new ArrayList<>();
        m_eventBus.subscribe("content.updated", (topic, data) -> {
            receivedTopics.add(topic);
            receivedData.add(data);
        });
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("resourceId", "abc-123");
        m_eventBus.publish("content.updated", eventData);
        assertEquals("Should receive 1 topic message", 1, receivedTopics.size());
        assertEquals("Topic name should match", "content.updated", receivedTopics.get(0));
        assertEquals("Data should be delivered", "abc-123", receivedData.get(0).get("resourceId"));
    }

    /**
     * Tests topic unsubscribe functionality.
     */
    public void testTopicUnsubscribe() {

        final AtomicInteger messageCount = new AtomicInteger(0);
        CmsEventBusService.I_CmsTopicSubscriber subscriber = (topic, data) -> messageCount.incrementAndGet();
        m_eventBus.subscribe("test.topic", subscriber);
        m_eventBus.publish("test.topic", Collections.emptyMap());
        assertEquals("Before unsubscribe, should receive 1 message", 1, messageCount.get());
        m_eventBus.unsubscribe("test.topic", subscriber);
        m_eventBus.publish("test.topic", Collections.emptyMap());
        assertEquals("After unsubscribe, should still be 1 message", 1, messageCount.get());
    }

    /**
     * Tests that publishing to a topic with no subscribers does not throw.
     */
    public void testPublishToEmptyTopic() {

        m_eventBus.publish("nonexistent.topic", Collections.emptyMap());
    }

    /**
     * Tests that subscriber errors don't prevent delivery to other subscribers,
     * matching the error isolation in CmsEventManager.fireEventHandler() at lines 195-202.
     */
    public void testSubscriberErrorIsolation() {

        final AtomicInteger successCount = new AtomicInteger(0);
        m_eventBus.subscribe("test.topic", (topic, data) -> {
            throw new RuntimeException("Subscriber error");
        });
        m_eventBus.subscribe("test.topic", (topic, data) -> successCount.incrementAndGet());
        m_eventBus.publish("test.topic", Collections.emptyMap());
        assertEquals("Second subscriber should still receive the message", 1, successCount.get());
    }

    /**
     * Tests multiple subscribers on the same topic.
     */
    public void testMultipleSubscribers() {

        final AtomicInteger count1 = new AtomicInteger(0);
        final AtomicInteger count2 = new AtomicInteger(0);
        final AtomicInteger count3 = new AtomicInteger(0);
        m_eventBus.subscribe("multi.topic", (topic, data) -> count1.incrementAndGet());
        m_eventBus.subscribe("multi.topic", (topic, data) -> count2.incrementAndGet());
        m_eventBus.subscribe("multi.topic", (topic, data) -> count3.incrementAndGet());
        m_eventBus.publish("multi.topic", Collections.emptyMap());
        assertEquals("Subscriber 1 should receive message", 1, count1.get());
        assertEquals("Subscriber 2 should receive message", 1, count2.get());
        assertEquals("Subscriber 3 should receive message", 1, count3.get());
    }

    /**
     * Tests that the local event manager is accessible.
     */
    public void testGetLocalEventManager() {

        assertNotNull("Local event manager should not be null", m_eventBus.getLocalEventManager());
    }
}
