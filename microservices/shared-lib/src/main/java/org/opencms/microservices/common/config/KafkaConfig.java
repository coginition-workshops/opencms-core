package org.opencms.microservices.common.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    public NewTopic contentChangesTopic() {
        return TopicBuilder.name("opencms.content.changes")
                .partitions(6)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic contentLocksTopic() {
        return TopicBuilder.name("opencms.content.locks")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic publishEventsTopic() {
        return TopicBuilder.name("opencms.publish.events")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic authEventsTopic() {
        return TopicBuilder.name("opencms.auth.events")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic authPermissionsTopic() {
        return TopicBuilder.name("opencms.auth.permissions")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic cacheInvalidationTopic() {
        return TopicBuilder.name("opencms.cache.invalidation")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic siteEventsTopic() {
        return TopicBuilder.name("opencms.site.events")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic moduleEventsTopic() {
        return TopicBuilder.name("opencms.module.events")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic searchCommandsTopic() {
        return TopicBuilder.name("opencms.search.commands")
                .partitions(3)
                .replicas(1)
                .build();
    }
}
