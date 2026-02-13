package org.opencms.microservices.workplace.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;

@Service
public class WorkplaceBffService {

    private final WebClient authClient;
    private final WebClient contentClient;
    private final WebClient publishClient;
    private final WebClient searchClient;

    public WorkplaceBffService(
            @Value("${opencms.services.auth-url}") String authUrl,
            @Value("${opencms.services.content-url}") String contentUrl,
            @Value("${opencms.services.publish-url}") String publishUrl,
            @Value("${opencms.services.search-url}") String searchUrl) {
        this.authClient = WebClient.builder().baseUrl(authUrl).build();
        this.contentClient = WebClient.builder().baseUrl(contentUrl).build();
        this.publishClient = WebClient.builder().baseUrl(publishUrl).build();
        this.searchClient = WebClient.builder().baseUrl(searchUrl).build();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getExplorerView(String path, String token) {
        Map<String, Object> resource = contentClient.get()
                .uri("/content/resource" + path)
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        return Map.of(
                "resource", resource != null ? resource : Map.of(),
                "path", path
        );
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getDashboard(String token) {
        List<?> publishQueue = publishClient.get()
                .uri("/publish/queue")
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .bodyToMono(List.class)
                .block();

        return Map.of(
                "publishQueue", publishQueue != null ? publishQueue : List.of()
        );
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> search(String query, String token) {
        Map<String, Object> searchRequest = Map.of(
                "query", query,
                "rows", 20
        );

        Map<String, Object> results = searchClient.post()
                .uri("/search/query")
                .header("Authorization", "Bearer " + token)
                .bodyValue(searchRequest)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        return results != null ? results : Map.of();
    }

    public List<Map<String, Object>> getWorkplaceApps() {
        return List.of(
                Map.of("id", "explorer", "name", "File Explorer", "icon", "folder",
                        "path", "/workplace/explorer", "description", "Browse and manage VFS resources"),
                Map.of("id", "publish", "name", "Publish Queue", "icon", "publish",
                        "path", "/workplace/publish", "description", "Manage publish jobs"),
                Map.of("id", "accounts", "name", "Accounts", "icon", "people",
                        "path", "/workplace/accounts", "description", "Manage users and groups"),
                Map.of("id", "sites", "name", "Site Manager", "icon", "web",
                        "path", "/workplace/sites", "description", "Manage sites"),
                Map.of("id", "modules", "name", "Module Manager", "icon", "extension",
                        "path", "/workplace/modules", "description", "Manage modules"),
                Map.of("id", "search", "name", "Search", "icon", "search",
                        "path", "/workplace/search", "description", "Search content")
        );
    }
}
