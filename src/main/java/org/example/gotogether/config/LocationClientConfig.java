package org.example.gotogether.config;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class LocationClientConfig {
    @Bean
    RestClient photonRestClient(
            RestClient.Builder builder,
            @Value("${app.locations.photon.base-url}") String baseUrl,
            @Value("${app.locations.photon.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${app.locations.photon.read-timeout-ms:3000}") long readTimeoutMs
    ) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        return builder
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader("User-Agent", "GoTogether/1.0 (location autocomplete)")
                .build();
    }
}
