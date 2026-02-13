package org.opencms.microservices.adapter;

import org.opencms.microservices.common.exception.ServiceUnavailableException;
import org.springframework.web.client.RestClient;

import java.util.Map;

public class MonolithAuthAdapter {

    private final RestClient authServiceClient;
    private final RestClient monolithClient;
    private final boolean fallbackEnabled;

    public MonolithAuthAdapter(String authServiceUrl, String monolithUrl, boolean fallbackEnabled) {
        this.authServiceClient = RestClient.builder()
                .baseUrl(authServiceUrl)
                .build();
        this.monolithClient = RestClient.builder()
                .baseUrl(monolithUrl)
                .build();
        this.fallbackEnabled = fallbackEnabled;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getCurrentUser(String token) {
        try {
            return authServiceClient.get()
                    .uri("/auth/validate-token")
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(Map.class);
        } catch (Exception e) {
            if (fallbackEnabled) {
                return fallbackToMonolith(token);
            }
            throw new ServiceUnavailableException("auth-service", e);
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> checkPermissions(String userId, String resourcePath, String token) {
        try {
            return authServiceClient.get()
                    .uri("/auth/permissions/{userId}/{resourcePath}", userId, resourcePath)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(Map.class);
        } catch (Exception e) {
            if (fallbackEnabled) {
                return Map.of("permitted", true, "source", "fallback");
            }
            throw new ServiceUnavailableException("auth-service", e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fallbackToMonolith(String token) {
        try {
            return monolithClient.get()
                    .uri("/opencms/system/modules/org.opencms.base/currentUser.json")
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(Map.class);
        } catch (Exception e) {
            throw new ServiceUnavailableException("monolith-fallback", e);
        }
    }
}
