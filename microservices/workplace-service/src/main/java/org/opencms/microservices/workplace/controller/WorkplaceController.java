package org.opencms.microservices.workplace.controller;

import org.opencms.microservices.workplace.service.WorkplaceBffService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/workplace")
public class WorkplaceController {

    private final WorkplaceBffService bffService;

    public WorkplaceController(WorkplaceBffService bffService) {
        this.bffService = bffService;
    }

    @GetMapping("/apps")
    public ResponseEntity<List<Map<String, Object>>> getApps() {
        return ResponseEntity.ok(bffService.getWorkplaceApps());
    }

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboard(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        String token = extractToken(authHeader);
        return ResponseEntity.ok(bffService.getDashboard(token));
    }

    @GetMapping("/explorer")
    public ResponseEntity<Map<String, Object>> getExplorerView(
            @RequestParam(defaultValue = "/") String path,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        String token = extractToken(authHeader);
        return ResponseEntity.ok(bffService.getExplorerView(path, token));
    }

    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> search(
            @RequestParam String query,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        String token = extractToken(authHeader);
        return ResponseEntity.ok(bffService.search(query, token));
    }

    private String extractToken(String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return "";
    }
}
