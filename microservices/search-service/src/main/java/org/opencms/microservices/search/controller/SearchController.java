package org.opencms.microservices.search.controller;

import org.opencms.microservices.search.dto.IndexStatusResponse;
import org.opencms.microservices.search.dto.SearchQueryRequest;
import org.opencms.microservices.search.dto.SearchResult;
import org.opencms.microservices.search.service.SolrSearchService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/search")
public class SearchController {

    private final SolrSearchService searchService;

    public SearchController(SolrSearchService searchService) {
        this.searchService = searchService;
    }

    @PostMapping("/query")
    public ResponseEntity<SearchResult> search(@RequestBody SearchQueryRequest request) throws Exception {
        SearchResult result = searchService.search(request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/index/{indexName}/rebuild")
    public ResponseEntity<Map<String, String>> rebuildIndex(@PathVariable String indexName) throws Exception {
        searchService.rebuildIndex(indexName);
        return ResponseEntity.ok(Map.of("status", "rebuild initiated", "index", indexName));
    }

    @PostMapping("/index/{indexName}/update")
    public ResponseEntity<Map<String, String>> updateIndex(@PathVariable String indexName,
                                                            @RequestBody Map<String, Object> document) throws Exception {
        searchService.updateIndex(indexName, document);
        return ResponseEntity.ok(Map.of("status", "updated", "index", indexName));
    }

    @GetMapping("/index/{indexName}/status")
    public ResponseEntity<IndexStatusResponse> getIndexStatus(@PathVariable String indexName) throws Exception {
        IndexStatusResponse status = searchService.getIndexStatus(indexName);
        return ResponseEntity.ok(status);
    }

    @DeleteMapping("/index/{indexName}")
    public ResponseEntity<Map<String, String>> deleteIndex(@PathVariable String indexName) throws Exception {
        searchService.deleteIndex(indexName);
        return ResponseEntity.ok(Map.of("status", "deleted", "index", indexName));
    }
}
