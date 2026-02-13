package org.opencms.microservices.publish.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.opencms.microservices.publish.dto.CreatePublishJobRequest;
import org.opencms.microservices.publish.dto.PublishJobDto;
import org.opencms.microservices.publish.service.PublishEngine;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/publish")
public class PublishController {

    private final PublishEngine publishEngine;

    public PublishController(PublishEngine publishEngine) {
        this.publishEngine = publishEngine;
    }

    @PostMapping("/job")
    public ResponseEntity<PublishJobDto> createPublishJob(
            @Valid @RequestBody CreatePublishJobRequest request,
            HttpServletRequest httpRequest) {
        String userId = httpRequest.getHeader("X-User-Id");
        if (userId == null) {
            userId = "anonymous";
        }
        PublishJobDto job = publishEngine.createPublishJob(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(job);
    }

    @GetMapping("/job/{jobId}")
    public ResponseEntity<PublishJobDto> getPublishJob(@PathVariable String jobId) {
        PublishJobDto job = publishEngine.getPublishJob(jobId);
        return ResponseEntity.ok(job);
    }

    @GetMapping("/queue")
    public ResponseEntity<List<PublishJobDto>> getPublishQueue() {
        List<PublishJobDto> queue = publishEngine.getPublishQueue();
        return ResponseEntity.ok(queue);
    }

    @DeleteMapping("/job/{jobId}")
    public ResponseEntity<Void> cancelPublishJob(@PathVariable String jobId) {
        publishEngine.cancelPublishJob(jobId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/history")
    public ResponseEntity<List<PublishJobDto>> getPublishHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        List<PublishJobDto> history = publishEngine.getPublishHistory(page, size);
        return ResponseEntity.ok(history);
    }
}
