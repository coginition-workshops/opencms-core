package org.opencms.microservices.site.controller;

import jakarta.validation.Valid;
import org.opencms.microservices.site.dto.CreateSiteRequest;
import org.opencms.microservices.site.dto.SiteDto;
import org.opencms.microservices.site.service.SiteManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/sites")
public class SiteController {

    private final SiteManagementService siteService;

    public SiteController(SiteManagementService siteService) {
        this.siteService = siteService;
    }

    @GetMapping
    public ResponseEntity<List<SiteDto>> getAllSites() {
        return ResponseEntity.ok(siteService.getAllSites());
    }

    @GetMapping("/{siteId}")
    public ResponseEntity<SiteDto> getSite(@PathVariable String siteId) {
        return ResponseEntity.ok(siteService.getSiteById(siteId));
    }

    @GetMapping("/by-root")
    public ResponseEntity<SiteDto> getSiteBySiteRoot(@RequestParam String siteRoot) {
        return ResponseEntity.ok(siteService.getSiteBySiteRoot(siteRoot));
    }

    @GetMapping("/match")
    public ResponseEntity<SiteDto> matchSite(@RequestParam String serverUrl) {
        return ResponseEntity.ok(siteService.matchSite(serverUrl));
    }

    @PostMapping
    public ResponseEntity<SiteDto> createSite(@Valid @RequestBody CreateSiteRequest request) {
        SiteDto site = siteService.createSite(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(site);
    }

    @PutMapping("/{siteId}")
    public ResponseEntity<SiteDto> updateSite(@PathVariable String siteId,
                                               @Valid @RequestBody CreateSiteRequest request) {
        return ResponseEntity.ok(siteService.updateSite(siteId, request));
    }

    @DeleteMapping("/{siteId}")
    public ResponseEntity<Void> deleteSite(@PathVariable String siteId) {
        siteService.deleteSite(siteId);
        return ResponseEntity.noContent().build();
    }
}
