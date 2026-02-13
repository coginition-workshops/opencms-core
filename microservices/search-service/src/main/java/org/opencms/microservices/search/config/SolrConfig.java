package org.opencms.microservices.search.config;

import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.impl.Http2SolrClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SolrConfig {

    @Value("${opencms.solr.url}")
    private String solrUrl;

    @Value("${opencms.solr.connection-timeout-ms:5000}")
    private int connectionTimeoutMs;

    @Bean
    public SolrClient solrClient() {
        return new Http2SolrClient.Builder(solrUrl)
                .withConnectionTimeout(connectionTimeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
                .build();
    }
}
