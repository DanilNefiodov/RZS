package com.ua.gamestore.config;

import org.apache.hc.core5.http.HttpHost;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.transport.OpenSearchTransport;
import org.opensearch.client.transport.httpclient5.ApacheHttpClient5TransportBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "gamestore.opensearch.enabled", havingValue = "true", matchIfMissing = true)
public class OpenSearchConfig {
    @Bean
    public OpenSearchClient openSearchClient(
            @Value("${gamestore.opensearch.scheme:http}") String scheme,
            @Value("${gamestore.opensearch.host:localhost}") String host,
            @Value("${gamestore.opensearch.port:9200}") int port) {
        OpenSearchTransport transport =
                ApacheHttpClient5TransportBuilder.builder(new HttpHost(scheme, host, port)).build();
        return new OpenSearchClient(transport);
    }
}
