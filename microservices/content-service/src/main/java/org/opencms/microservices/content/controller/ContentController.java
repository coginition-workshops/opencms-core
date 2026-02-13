package org.opencms.microservices.content.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.opencms.microservices.content.dto.CopyMoveRequest;
import org.opencms.microservices.content.dto.CreateResourceRequest;
import org.opencms.microservices.content.dto.ResourceDto;
import org.opencms.microservices.content.dto.UpdateResourceRequest;
import org.opencms.microservices.content.service.ContentManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/content")
public class ContentController {

    private final ContentManagementService contentService;

    public ContentController(ContentManagementService contentService) {
        this.contentService = contentService;
    }

    @GetMapping("/resource/**")
    public ResponseEntity<ResourceDto> getResource(HttpServletRequest request) {
        String path = extractPath(request);
        ResourceDto resource = contentService.getResource(path);
        return ResponseEntity.ok(resource);
    }

    @PostMapping("/resource")
    public ResponseEntity<ResourceDto> createResource(
            @Valid @RequestBody CreateResourceRequest createRequest,
            HttpServletRequest request) {
        String userId = getUserId(request);
        ResourceDto resource = contentService.createResource(createRequest, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(resource);
    }

    @PutMapping("/resource/**")
    public ResponseEntity<ResourceDto> updateResource(
            @RequestBody UpdateResourceRequest updateRequest,
            HttpServletRequest request) {
        String path = extractPath(request);
        String userId = getUserId(request);
        ResourceDto resource = contentService.updateResource(path, updateRequest, userId);
        return ResponseEntity.ok(resource);
    }

    @DeleteMapping("/resource/**")
    public ResponseEntity<Void> deleteResource(HttpServletRequest request) {
        String path = extractPath(request);
        String userId = getUserId(request);
        contentService.deleteResource(path, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/resource/**/lock")
    public ResponseEntity<Void> lockResource(HttpServletRequest request) {
        String path = extractLockPath(request);
        String userId = getUserId(request);
        contentService.lockResource(path, userId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/resource/**/lock")
    public ResponseEntity<Void> unlockResource(HttpServletRequest request) {
        String path = extractLockPath(request);
        String userId = getUserId(request);
        contentService.unlockResource(path, userId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/resource/**/properties")
    public ResponseEntity<Map<String, String>> getProperties(HttpServletRequest request) {
        String path = extractPropertiesPath(request);
        Map<String, String> properties = contentService.getProperties(path);
        return ResponseEntity.ok(properties);
    }

    @PutMapping("/resource/**/properties")
    public ResponseEntity<Void> updateProperties(
            @RequestBody Map<String, String> properties,
            HttpServletRequest request) {
        String path = extractPropertiesPath(request);
        String userId = getUserId(request);
        contentService.updateProperties(path, properties, userId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/resource/**/copy")
    public ResponseEntity<ResourceDto> copyResource(
            @Valid @RequestBody CopyMoveRequest copyRequest,
            HttpServletRequest request) {
        String path = extractActionPath(request, "/copy");
        String userId = getUserId(request);
        ResourceDto resource = contentService.copyResource(path, copyRequest, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(resource);
    }

    @PostMapping("/resource/**/move")
    public ResponseEntity<ResourceDto> moveResource(
            @Valid @RequestBody CopyMoveRequest moveRequest,
            HttpServletRequest request) {
        String path = extractActionPath(request, "/move");
        String userId = getUserId(request);
        ResourceDto resource = contentService.moveResource(path, moveRequest, userId);
        return ResponseEntity.ok(resource);
    }

    private String extractPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.substring("/content/resource".length());
    }

    private String extractLockPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String path = uri.substring("/content/resource".length());
        return path.endsWith("/lock") ? path.substring(0, path.length() - 5) : path;
    }

    private String extractPropertiesPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String path = uri.substring("/content/resource".length());
        return path.endsWith("/properties") ? path.substring(0, path.length() - 11) : path;
    }

    private String extractActionPath(HttpServletRequest request, String action) {
        String uri = request.getRequestURI();
        String path = uri.substring("/content/resource".length());
        return path.endsWith(action) ? path.substring(0, path.length() - action.length()) : path;
    }

    private String getUserId(HttpServletRequest request) {
        String userId = request.getHeader("X-User-Id");
        return userId != null ? userId : "anonymous";
    }
}
