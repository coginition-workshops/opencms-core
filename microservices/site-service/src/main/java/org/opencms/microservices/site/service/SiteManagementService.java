package org.opencms.microservices.site.service;

import org.opencms.microservices.site.dto.CreateSiteRequest;
import org.opencms.microservices.site.dto.SiteAliasDto;
import org.opencms.microservices.site.dto.SiteDto;
import org.opencms.microservices.site.model.CmsSiteAliasEntity;
import org.opencms.microservices.site.model.CmsSiteEntity;
import org.opencms.microservices.site.repository.SiteAliasRepository;
import org.opencms.microservices.site.repository.SiteRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SiteManagementService {

    private static final String SITE_EVENTS_TOPIC = "opencms.site.events";

    private final SiteRepository siteRepository;
    private final SiteAliasRepository aliasRepository;
    private final KafkaTemplate<String, Map<String, Object>> kafkaTemplate;

    public SiteManagementService(SiteRepository siteRepository,
                                   SiteAliasRepository aliasRepository,
                                   KafkaTemplate<String, Map<String, Object>> kafkaTemplate) {
        this.siteRepository = siteRepository;
        this.aliasRepository = aliasRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    public List<SiteDto> getAllSites() {
        return siteRepository.findAll().stream()
                .map(this::toSiteDto)
                .collect(Collectors.toList());
    }

    public SiteDto getSiteById(String siteId) {
        CmsSiteEntity entity = siteRepository.findById(siteId)
                .orElseThrow(() -> new RuntimeException("Site not found: " + siteId));
        return toSiteDto(entity);
    }

    public SiteDto getSiteBySiteRoot(String siteRoot) {
        CmsSiteEntity entity = siteRepository.findBySiteRoot(siteRoot)
                .orElseThrow(() -> new RuntimeException("Site not found for root: " + siteRoot));
        return toSiteDto(entity);
    }

    public SiteDto matchSite(String serverUrl) {
        CmsSiteEntity entity = siteRepository.findByServerUrl(serverUrl)
                .orElse(null);

        if (entity == null) {
            CmsSiteAliasEntity alias = aliasRepository.findByAliasUrl(serverUrl).orElse(null);
            if (alias != null) {
                entity = siteRepository.findById(alias.getSiteId()).orElse(null);
            }
        }

        if (entity == null) {
            throw new RuntimeException("No site found matching: " + serverUrl);
        }
        return toSiteDto(entity);
    }

    @Transactional
    public SiteDto createSite(CreateSiteRequest request) {
        if (siteRepository.existsBySiteRoot(request.getSiteRoot())) {
            throw new RuntimeException("Site already exists: " + request.getSiteRoot());
        }

        CmsSiteEntity entity = new CmsSiteEntity();
        entity.setSiteId(UUID.randomUUID().toString());
        entity.setSiteRoot(request.getSiteRoot());
        entity.setTitle(request.getTitle());
        entity.setServerUrl(request.getServerUrl());
        entity.setSecureUrl(request.getSecureUrl());
        entity.setSslMode(request.getSslMode() != null ? request.getSslMode() : "no");
        entity.setPosition(request.getPosition());
        entity.setErrorPage(request.getErrorPage());
        entity.setIsWebserver(request.getIsWebserver() != null ? request.getIsWebserver() : false);
        entity.setDateCreated(System.currentTimeMillis());
        siteRepository.save(entity);

        if (request.getAliases() != null) {
            for (SiteAliasDto aliasDto : request.getAliases()) {
                CmsSiteAliasEntity alias = new CmsSiteAliasEntity();
                alias.setAliasId(UUID.randomUUID().toString());
                alias.setSiteId(entity.getSiteId());
                alias.setAliasUrl(aliasDto.getAliasUrl());
                alias.setRedirectMode(aliasDto.getRedirectMode());
                aliasRepository.save(alias);
            }
        }

        publishEvent("SITE_CREATED", entity.getSiteId(), entity.getSiteRoot());
        return toSiteDto(entity);
    }

    @Transactional
    public SiteDto updateSite(String siteId, CreateSiteRequest request) {
        CmsSiteEntity entity = siteRepository.findById(siteId)
                .orElseThrow(() -> new RuntimeException("Site not found: " + siteId));

        entity.setTitle(request.getTitle());
        entity.setServerUrl(request.getServerUrl());
        entity.setSecureUrl(request.getSecureUrl());
        if (request.getSslMode() != null) entity.setSslMode(request.getSslMode());
        if (request.getPosition() != null) entity.setPosition(request.getPosition());
        entity.setErrorPage(request.getErrorPage());
        if (request.getIsWebserver() != null) entity.setIsWebserver(request.getIsWebserver());
        siteRepository.save(entity);

        publishEvent("SITE_MODIFIED", entity.getSiteId(), entity.getSiteRoot());
        return toSiteDto(entity);
    }

    @Transactional
    public void deleteSite(String siteId) {
        CmsSiteEntity entity = siteRepository.findById(siteId)
                .orElseThrow(() -> new RuntimeException("Site not found: " + siteId));

        List<CmsSiteAliasEntity> aliases = aliasRepository.findBySiteId(siteId);
        aliasRepository.deleteAll(aliases);
        siteRepository.delete(entity);

        publishEvent("SITE_DELETED", siteId, entity.getSiteRoot());
    }

    private SiteDto toSiteDto(CmsSiteEntity entity) {
        SiteDto dto = new SiteDto();
        dto.setSiteId(entity.getSiteId());
        dto.setSiteRoot(entity.getSiteRoot());
        dto.setTitle(entity.getTitle());
        dto.setServerUrl(entity.getServerUrl());
        dto.setSecureUrl(entity.getSecureUrl());
        dto.setSslMode(entity.getSslMode());
        dto.setPosition(entity.getPosition());
        dto.setErrorPage(entity.getErrorPage());
        dto.setIsWebserver(entity.getIsWebserver());
        dto.setDateCreated(entity.getDateCreated());

        List<CmsSiteAliasEntity> aliases = aliasRepository.findBySiteId(entity.getSiteId());
        dto.setAliases(aliases.stream().map(a -> {
            SiteAliasDto aliasDto = new SiteAliasDto();
            aliasDto.setAliasId(a.getAliasId());
            aliasDto.setAliasUrl(a.getAliasUrl());
            aliasDto.setRedirectMode(a.getRedirectMode());
            return aliasDto;
        }).collect(Collectors.toList()));

        return dto;
    }

    private void publishEvent(String eventType, String siteId, String siteRoot) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId", UUID.randomUUID().toString());
        event.put("type", eventType);
        event.put("sourceService", "site-service");
        event.put("siteId", siteId);
        event.put("siteRoot", siteRoot);
        event.put("timestamp", Instant.now().toString());
        kafkaTemplate.send(SITE_EVENTS_TOPIC, siteId, event);
    }
}
