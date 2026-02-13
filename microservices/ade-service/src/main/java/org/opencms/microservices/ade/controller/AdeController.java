package org.opencms.microservices.ade.controller;

import org.opencms.microservices.ade.dto.AdeConfigurationDto;
import org.opencms.microservices.ade.dto.ContainerPageDto;
import org.opencms.microservices.ade.dto.SitemapEntryDto;
import org.opencms.microservices.ade.service.AdeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/ade")
public class AdeController {

    private final AdeService adeService;

    public AdeController(AdeService adeService) {
        this.adeService = adeService;
    }

    @GetMapping("/containerpage")
    public ResponseEntity<ContainerPageDto> getContainerPage(
            @RequestParam String path,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        String token = extractToken(authHeader);
        ContainerPageDto page = adeService.getContainerPage(path, token);
        return ResponseEntity.ok(page);
    }

    @PutMapping("/containerpage")
    public ResponseEntity<ContainerPageDto> saveContainerPage(
            @RequestParam String path,
            @RequestBody ContainerPageDto page,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        String token = extractToken(authHeader);
        ContainerPageDto saved = adeService.saveContainerPage(path, page, token);
        return ResponseEntity.ok(saved);
    }

    @GetMapping("/configuration")
    public ResponseEntity<AdeConfigurationDto> getConfiguration(@RequestParam String sitemapPath) {
        AdeConfigurationDto config = adeService.getConfiguration(sitemapPath);
        return ResponseEntity.ok(config);
    }

    @GetMapping("/sitemap")
    public ResponseEntity<SitemapEntryDto> getSitemap(
            @RequestParam(defaultValue = "/") String rootPath,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        String token = extractToken(authHeader);
        SitemapEntryDto sitemap = adeService.getSitemap(rootPath, token);
        return ResponseEntity.ok(sitemap);
    }

    @PostMapping("/sitemap/entry")
    public ResponseEntity<SitemapEntryDto> createSitemapEntry(
            @RequestParam String parentPath,
            @RequestBody SitemapEntryDto entry,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        String token = extractToken(authHeader);
        SitemapEntryDto created = adeService.createSitemapEntry(parentPath, entry, token);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/gallery")
    public ResponseEntity<List<Map<String, Object>>> getGalleryItems(
            @RequestParam String galleryPath,
            @RequestParam(required = false) String resourceType,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        String token = extractToken(authHeader);
        List<Map<String, Object>> items = adeService.getGalleryItems(galleryPath, resourceType, token);
        return ResponseEntity.ok(items);
    }

    private String extractToken(String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return "";
    }
}
