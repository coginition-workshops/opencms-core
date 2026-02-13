package org.opencms.microservices.publish.service;

import org.opencms.microservices.publish.dto.CreatePublishJobRequest;
import org.opencms.microservices.publish.dto.PublishJobDto;
import org.opencms.microservices.publish.dto.PublishResourceDto;
import org.opencms.microservices.publish.model.PublishJobEntity;
import org.opencms.microservices.publish.model.PublishJobEntity.JobState;
import org.opencms.microservices.publish.model.PublishResourceEntity;
import org.opencms.microservices.publish.repository.PublishJobRepository;
import org.opencms.microservices.publish.repository.PublishResourceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@EnableScheduling
public class PublishEngine {

    private static final Logger LOG = LoggerFactory.getLogger(PublishEngine.class);

    private final PublishJobRepository jobRepository;
    private final PublishResourceRepository resourceRepository;
    private final PublishEventService eventService;

    public PublishEngine(PublishJobRepository jobRepository,
                          PublishResourceRepository resourceRepository,
                          PublishEventService eventService) {
        this.jobRepository = jobRepository;
        this.resourceRepository = resourceRepository;
        this.eventService = eventService;
    }

    @Transactional
    public PublishJobDto createPublishJob(CreatePublishJobRequest request, String userId) {
        String jobId = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();

        PublishJobEntity job = new PublishJobEntity();
        job.setJobId(jobId);
        job.setProjectId(request.getProjectId());
        job.setUserId(userId);
        job.setJobState(JobState.QUEUED);
        job.setDateCreated(now);
        job.setResourceCount(request.getResourcePaths().size());
        jobRepository.save(job);

        for (String path : request.getResourcePaths()) {
            PublishResourceEntity resource = new PublishResourceEntity();
            resource.setJobId(jobId);
            resource.setResourceId(UUID.randomUUID().toString());
            resource.setResourcePath(path);
            resource.setResourceState(1);
            resource.setPublishState(0);
            resourceRepository.save(resource);
        }

        eventService.publishStarted(jobId, userId, request.getResourcePaths());
        return toJobDto(job);
    }

    public PublishJobDto getPublishJob(String jobId) {
        PublishJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Publish job not found: " + jobId));

        PublishJobDto dto = toJobDto(job);
        List<PublishResourceEntity> resources = resourceRepository.findByJobId(jobId);
        dto.setResources(resources.stream().map(this::toResourceDto).collect(Collectors.toList()));
        return dto;
    }

    public List<PublishJobDto> getPublishQueue() {
        return jobRepository.findActiveJobs().stream()
                .map(this::toJobDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public void cancelPublishJob(String jobId) {
        PublishJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Publish job not found: " + jobId));

        if (job.getJobState() == JobState.QUEUED) {
            job.setJobState(JobState.ABORTED);
            job.setDateFinished(System.currentTimeMillis());
            jobRepository.save(job);
        } else if (job.getJobState() == JobState.RUNNING) {
            job.setJobState(JobState.ABORTED);
            job.setDateFinished(System.currentTimeMillis());
            jobRepository.save(job);
        } else {
            throw new RuntimeException("Cannot cancel job in state: " + job.getJobState());
        }
    }

    public List<PublishJobDto> getPublishHistory(int page, int size) {
        Page<PublishJobEntity> historyPage = jobRepository
                .findByJobStateOrderByDateFinishedDesc(JobState.FINISHED, PageRequest.of(page, size));
        return historyPage.getContent().stream()
                .map(this::toJobDto)
                .collect(Collectors.toList());
    }

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void processQueue() {
        List<PublishJobEntity> runningJobs = jobRepository.findByJobStateIn(List.of(JobState.RUNNING));
        if (!runningJobs.isEmpty()) {
            return;
        }

        List<PublishJobEntity> queuedJobs = jobRepository
                .findByJobStateOrderByDateCreatedAsc(JobState.QUEUED);
        if (queuedJobs.isEmpty()) {
            return;
        }

        PublishJobEntity job = queuedJobs.get(0);
        executePublishJob(job);
    }

    private void executePublishJob(PublishJobEntity job) {
        LOG.info("Starting publish job: {}", job.getJobId());
        job.setJobState(JobState.RUNNING);
        job.setDateStarted(System.currentTimeMillis());
        jobRepository.save(job);

        try {
            List<PublishResourceEntity> resources = resourceRepository.findByJobId(job.getJobId());
            List<String> publishedPaths = resources.stream()
                    .map(PublishResourceEntity::getResourcePath)
                    .collect(Collectors.toList());

            for (PublishResourceEntity resource : resources) {
                resource.setPublishState(1);
                resourceRepository.save(resource);
            }

            job.setJobState(JobState.FINISHED);
            job.setDateFinished(System.currentTimeMillis());
            jobRepository.save(job);

            eventService.publishCompleted(job.getJobId(), job.getUserId(), publishedPaths);
            LOG.info("Publish job completed: {}", job.getJobId());

        } catch (Exception e) {
            LOG.error("Publish job failed: {}", job.getJobId(), e);
            job.setJobState(JobState.ERROR);
            job.setErrorMessage(e.getMessage());
            job.setDateFinished(System.currentTimeMillis());
            jobRepository.save(job);

            eventService.publishFailed(job.getJobId(), job.getUserId(), e.getMessage());
        }
    }

    private PublishJobDto toJobDto(PublishJobEntity entity) {
        PublishJobDto dto = new PublishJobDto();
        dto.setJobId(entity.getJobId());
        dto.setProjectId(entity.getProjectId());
        dto.setUserId(entity.getUserId());
        dto.setJobState(entity.getJobState().name());
        dto.setDateCreated(entity.getDateCreated());
        dto.setDateStarted(entity.getDateStarted());
        dto.setDateFinished(entity.getDateFinished());
        dto.setResourceCount(entity.getResourceCount());
        dto.setErrorMessage(entity.getErrorMessage());
        return dto;
    }

    private PublishResourceDto toResourceDto(PublishResourceEntity entity) {
        PublishResourceDto dto = new PublishResourceDto();
        dto.setResourceId(entity.getResourceId());
        dto.setResourcePath(entity.getResourcePath());
        dto.setResourceState(entity.getResourceState());
        dto.setPublishState(entity.getPublishState());
        return dto;
    }
}
