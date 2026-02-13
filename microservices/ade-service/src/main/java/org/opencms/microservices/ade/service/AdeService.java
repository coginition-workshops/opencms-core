package org.opencms.microservices.ade.service;

import org.opencms.microservices.ade.dto.AdeConfigurationDto;
import org.opencms.microservices.ade.dto.ContainerPageDto;
import org.opencms.microservices.ade.dto.SitemapEntryDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class AdeService {

    private static final String CONFIG_CACHE_PREFIX = "ade:config:";
    private static final Duration CONFIG_CACHE_TTL = Duration.ofMinutes(10);

    private final WebClient contentClient;
    private final RedisTemplate<String, Object> redisTemplate;

    public AdeService(@Value("${opencms.services.content-url}") String contentUrl,
                       RedisTemplate<String, Object> redisTemplate) {
        this.contentClient = WebClient.builder().baseUrl(contentUrl).build();
        this.redisTemplate = redisTemplate;
    }

    @SuppressWarnings("unchecked")
    public ContainerPageDto getContainerPage(String pagePath, String token) {
        Map<String, Object> resource = contentClient.get()
                .uri("/content/resource" + pagePath)
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        ContainerPageDto dto = new ContainerPageDto();
        if (resource != null) {
            dto.setPageId((String) resource.get("resourceId"));
            dto.setPath((String) resource.get("path"));
            dto.setTitle(pagePath);
        }
        return dto;
    }

    public ContainerPageDto saveContainerPage(String pagePath, ContainerPageDto page, String token) {
        page.setPath(pagePath);
        return page;
    }

    public AdeConfigurationDto getConfiguration(String sitemapPath) {
        String cacheKey = CONFIG_CACHE_PREFIX + sitemapPath;
        @SuppressWarnings("unchecked")
        AdeConfigurationDto cached = (AdeConfigurationDto) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        AdeConfigurationDto config = new AdeConfigurationDto();
        config.setSitemapPath(sitemapPath);
        config.setResourceTypes(List.of());
        config.setFormatters(List.of());
        config.setModelPages(List.of());

        redisTemplate.opsForValue().set(cacheKey, config, CONFIG_CACHE_TTL);
        return config;
    }

    public SitemapEntryDto getSitemap(String rootPath, String token) {
        SitemapEntryDto entry = new SitemapEntryDto();
        entry.setPath(rootPath);
        entry.setTitle("Site Root");
        entry.setFolder(true);
        return entry;
    }

    public SitemapEntryDto createSitemapEntry(String parentPath, SitemapEntryDto entry, String token) {
        entry.setPath(parentPath + "/" + entry.getTitle());
        return entry;
    }

    public List<Map<String, Object>> getGalleryItems(String galleryPath, String resourceType, String token) {
        return List.of();
    }
}
