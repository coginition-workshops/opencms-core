package org.opencms.microservices.content.service;

import org.opencms.microservices.content.dto.CopyMoveRequest;
import org.opencms.microservices.content.dto.CreateResourceRequest;
import org.opencms.microservices.content.dto.ResourceDto;
import org.opencms.microservices.content.dto.UpdateResourceRequest;
import org.opencms.microservices.content.model.CmsContentEntity;
import org.opencms.microservices.content.model.CmsPropertyEntity;
import org.opencms.microservices.content.model.CmsResourceEntity;
import org.opencms.microservices.content.model.CmsResourceLockEntity;
import org.opencms.microservices.content.model.CmsStructureEntity;
import org.opencms.microservices.content.repository.ContentRepository;
import org.opencms.microservices.content.repository.PropertyRepository;
import org.opencms.microservices.content.repository.ResourceLockRepository;
import org.opencms.microservices.content.repository.ResourceRepository;
import org.opencms.microservices.content.repository.StructureRepository;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ContentManagementService {

    private static final String CACHE_PREFIX = "content:resource:";
    private static final Duration CACHE_TTL = Duration.ofSeconds(300);

    private final ResourceRepository resourceRepository;
    private final StructureRepository structureRepository;
    private final ContentRepository contentRepository;
    private final PropertyRepository propertyRepository;
    private final ResourceLockRepository lockRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ContentEventService eventService;

    public ContentManagementService(ResourceRepository resourceRepository,
                                     StructureRepository structureRepository,
                                     ContentRepository contentRepository,
                                     PropertyRepository propertyRepository,
                                     ResourceLockRepository lockRepository,
                                     RedisTemplate<String, Object> redisTemplate,
                                     ContentEventService eventService) {
        this.resourceRepository = resourceRepository;
        this.structureRepository = structureRepository;
        this.contentRepository = contentRepository;
        this.propertyRepository = propertyRepository;
        this.lockRepository = lockRepository;
        this.redisTemplate = redisTemplate;
        this.eventService = eventService;
    }

    public ResourceDto getResource(String path) {
        String cacheKey = CACHE_PREFIX + path;
        @SuppressWarnings("unchecked")
        ResourceDto cached = (ResourceDto) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        CmsStructureEntity structure = structureRepository.findByResourcePath(path)
                .orElseThrow(() -> new RuntimeException("Resource not found: " + path));

        CmsResourceEntity resource = resourceRepository.findById(structure.getResourceId())
                .orElseThrow(() -> new RuntimeException("Resource data not found: " + structure.getResourceId()));

        ResourceDto dto = toResourceDto(structure, resource);
        redisTemplate.opsForValue().set(cacheKey, dto, CACHE_TTL);
        return dto;
    }

    @Transactional
    public ResourceDto createResource(CreateResourceRequest request, String userId) {
        if (structureRepository.existsByResourcePath(request.getPath())) {
            throw new RuntimeException("Resource already exists: " + request.getPath());
        }

        String resourceId = UUID.randomUUID().toString();
        String structureId = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();

        CmsResourceEntity resource = new CmsResourceEntity();
        resource.setResourceId(resourceId);
        resource.setResourceType(request.getResourceType());
        resource.setResourceFlags(0);
        resource.setDateCreated(now);
        resource.setDateLastModified(now);
        resource.setResourceState(0);
        resource.setResourceSize(request.getContent() != null ? request.getContent().length : 0);
        resource.setUserCreated(userId);
        resource.setUserLastModified(userId);
        resource.setSiblingCount(1);
        resource.setDateContent(now);
        resource.setResourceVersion(1);
        resourceRepository.save(resource);

        String parentPath = request.getPath().substring(0, request.getPath().lastIndexOf('/') + 1);
        String parentId = structureRepository.findByResourcePath(parentPath)
                .map(CmsStructureEntity::getStructureId)
                .orElse(null);

        CmsStructureEntity structure = new CmsStructureEntity();
        structure.setStructureId(structureId);
        structure.setResourceId(resourceId);
        structure.setResourcePath(request.getPath());
        structure.setStructureState(0);
        structure.setParentId(parentId);
        structure.setStructureVersion(1);
        structureRepository.save(structure);

        if (request.getContent() != null) {
            CmsContentEntity content = new CmsContentEntity();
            content.setResourceId(resourceId);
            content.setFileContent(request.getContent());
            content.setPublishTagFrom(0);
            content.setPublishTagTo(0);
            content.setOnlineFlag(0);
            contentRepository.save(content);
        }

        ResourceDto dto = toResourceDto(structure, resource);
        eventService.publishResourceCreated(resourceId, request.getPath(), userId);
        return dto;
    }

    @Transactional
    public ResourceDto updateResource(String path, UpdateResourceRequest request, String userId) {
        CmsStructureEntity structure = structureRepository.findByResourcePath(path)
                .orElseThrow(() -> new RuntimeException("Resource not found: " + path));

        CmsResourceEntity resource = resourceRepository.findById(structure.getResourceId())
                .orElseThrow(() -> new RuntimeException("Resource data not found"));

        checkLock(path, userId);

        resource.setDateLastModified(System.currentTimeMillis());
        resource.setUserLastModified(userId);
        resource.setResourceState(1);
        resource.setResourceVersion(resource.getResourceVersion() + 1);

        if (request.getContent() != null) {
            resource.setResourceSize(request.getContent().length);
            resource.setDateContent(System.currentTimeMillis());

            CmsContentEntity content = contentRepository.findById(structure.getResourceId())
                    .orElse(new CmsContentEntity());
            content.setResourceId(structure.getResourceId());
            content.setFileContent(request.getContent());
            contentRepository.save(content);
        }

        if (request.getResourceFlags() != null) {
            resource.setResourceFlags(request.getResourceFlags());
        }

        resourceRepository.save(resource);
        invalidateCache(path);

        ResourceDto dto = toResourceDto(structure, resource);
        eventService.publishResourceModified(resource.getResourceId(), path, userId);
        return dto;
    }

    @Transactional
    public void deleteResource(String path, String userId) {
        CmsStructureEntity structure = structureRepository.findByResourcePath(path)
                .orElseThrow(() -> new RuntimeException("Resource not found: " + path));

        checkLock(path, userId);

        contentRepository.deleteById(structure.getResourceId());
        structureRepository.delete(structure);

        List<CmsStructureEntity> siblings = structureRepository.findByResourceId(structure.getResourceId());
        if (siblings.isEmpty()) {
            resourceRepository.deleteById(structure.getResourceId());
        }

        invalidateCache(path);
        eventService.publishResourceDeleted(structure.getResourceId(), path, userId);
    }

    @Transactional
    public void lockResource(String path, String userId) {
        if (!structureRepository.existsByResourcePath(path)) {
            throw new RuntimeException("Resource not found: " + path);
        }

        Optional<CmsResourceLockEntity> existingLock = lockRepository.findByResourcePath(path);
        if (existingLock.isPresent() && !existingLock.get().getUserId().equals(userId)) {
            throw new RuntimeException("Resource is locked by another user");
        }

        CmsResourceLockEntity lock = existingLock.orElse(new CmsResourceLockEntity());
        lock.setResourcePath(path);
        lock.setUserId(userId);
        lock.setLockType(1);
        lock.setLockTime(System.currentTimeMillis());
        lockRepository.save(lock);

        eventService.publishResourceLocked(path, userId);
    }

    @Transactional
    public void unlockResource(String path, String userId) {
        Optional<CmsResourceLockEntity> lockOpt = lockRepository.findByResourcePath(path);
        if (lockOpt.isPresent()) {
            CmsResourceLockEntity lock = lockOpt.get();
            if (!lock.getUserId().equals(userId)) {
                throw new RuntimeException("Cannot unlock resource locked by another user");
            }
            lockRepository.delete(lock);
            eventService.publishResourceUnlocked(path, userId);
        }
    }

    public Map<String, String> getProperties(String path) {
        CmsStructureEntity structure = structureRepository.findByResourcePath(path)
                .orElseThrow(() -> new RuntimeException("Resource not found: " + path));

        List<CmsPropertyEntity> structureProps = propertyRepository
                .findByMappingIdAndType(structure.getStructureId(), 1);
        List<CmsPropertyEntity> resourceProps = propertyRepository
                .findByMappingIdAndType(structure.getResourceId(), 2);

        Map<String, String> properties = new HashMap<>();
        resourceProps.forEach(p -> properties.put(p.getPropertyDefId(), p.getPropertyValue()));
        structureProps.forEach(p -> properties.put(p.getPropertyDefId(), p.getPropertyValue()));
        return properties;
    }

    @Transactional
    public void updateProperties(String path, Map<String, String> properties, String userId) {
        CmsStructureEntity structure = structureRepository.findByResourcePath(path)
                .orElseThrow(() -> new RuntimeException("Resource not found: " + path));

        checkLock(path, userId);

        properties.forEach((key, value) -> {
            List<CmsPropertyEntity> existing = propertyRepository
                    .findByMappingIdAndType(structure.getStructureId(), 1);
            Optional<CmsPropertyEntity> prop = existing.stream()
                    .filter(p -> p.getPropertyDefId().equals(key))
                    .findFirst();

            if (prop.isPresent()) {
                prop.get().setPropertyValue(value);
                propertyRepository.save(prop.get());
            } else {
                CmsPropertyEntity newProp = new CmsPropertyEntity();
                newProp.setPropertyId(UUID.randomUUID().toString());
                newProp.setPropertyDefId(key);
                newProp.setPropertyMappingId(structure.getStructureId());
                newProp.setPropertyMappingType(1);
                newProp.setPropertyValue(value);
                propertyRepository.save(newProp);
            }
        });

        invalidateCache(path);
        eventService.publishResourceModified(structure.getResourceId(), path, userId);
    }

    @Transactional
    public ResourceDto copyResource(String sourcePath, CopyMoveRequest request, String userId) {
        ResourceDto source = getResource(sourcePath);

        CreateResourceRequest createRequest = new CreateResourceRequest();
        createRequest.setPath(request.getDestinationPath());
        createRequest.setResourceType(source.getResourceType());

        Optional<CmsContentEntity> sourceContent = contentRepository.findById(source.getResourceId());
        sourceContent.ifPresent(c -> createRequest.setContent(c.getFileContent()));

        ResourceDto newResource = createResource(createRequest, userId);
        eventService.publishResourceCopied(source.getResourceId(), sourcePath,
                request.getDestinationPath(), userId);
        return newResource;
    }

    @Transactional
    public ResourceDto moveResource(String sourcePath, CopyMoveRequest request, String userId) {
        CmsStructureEntity structure = structureRepository.findByResourcePath(sourcePath)
                .orElseThrow(() -> new RuntimeException("Resource not found: " + sourcePath));

        checkLock(sourcePath, userId);

        structure.setResourcePath(request.getDestinationPath());
        structureRepository.save(structure);

        invalidateCache(sourcePath);
        invalidateCache(request.getDestinationPath());

        CmsResourceEntity resource = resourceRepository.findById(structure.getResourceId())
                .orElseThrow(() -> new RuntimeException("Resource data not found"));

        eventService.publishResourceMoved(resource.getResourceId(), sourcePath,
                request.getDestinationPath(), userId);
        return toResourceDto(structure, resource);
    }

    private void checkLock(String path, String userId) {
        Optional<CmsResourceLockEntity> lockOpt = lockRepository.findByResourcePath(path);
        if (lockOpt.isPresent() && !lockOpt.get().getUserId().equals(userId)) {
            throw new RuntimeException("Resource is locked by user: " + lockOpt.get().getUserId());
        }
    }

    private void invalidateCache(String path) {
        redisTemplate.delete(CACHE_PREFIX + path);
    }

    private ResourceDto toResourceDto(CmsStructureEntity structure, CmsResourceEntity resource) {
        ResourceDto dto = new ResourceDto();
        dto.setResourceId(resource.getResourceId());
        dto.setStructureId(structure.getStructureId());
        dto.setPath(structure.getResourcePath());
        dto.setResourceType(resource.getResourceType());
        dto.setResourceState(resource.getResourceState());
        dto.setResourceSize(resource.getResourceSize());
        dto.setDateCreated(resource.getDateCreated());
        dto.setDateLastModified(resource.getDateLastModified());
        dto.setDateReleased(structure.getDateReleased());
        dto.setDateExpired(structure.getDateExpired());
        dto.setUserCreated(resource.getUserCreated());
        dto.setUserLastModified(resource.getUserLastModified());
        dto.setVersion(resource.getResourceVersion());

        Optional<CmsResourceLockEntity> lock = lockRepository.findByResourcePath(structure.getResourcePath());
        dto.setLocked(lock.isPresent());
        lock.ifPresent(l -> dto.setLockedByUserId(l.getUserId()));

        return dto;
    }
}
