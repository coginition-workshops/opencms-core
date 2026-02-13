package org.opencms.microservices.module.service;

import org.opencms.microservices.module.dto.InstallModuleRequest;
import org.opencms.microservices.module.dto.ModuleDto;
import org.opencms.microservices.module.model.CmsModuleEntity;
import org.opencms.microservices.module.repository.ModuleRepository;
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
public class ModuleManagementService {

    private static final String MODULE_EVENTS_TOPIC = "opencms.module.events";

    private final ModuleRepository moduleRepository;
    private final KafkaTemplate<String, Map<String, Object>> kafkaTemplate;

    public ModuleManagementService(ModuleRepository moduleRepository,
                                     KafkaTemplate<String, Map<String, Object>> kafkaTemplate) {
        this.moduleRepository = moduleRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    public List<ModuleDto> getAllModules() {
        return moduleRepository.findAll().stream()
                .map(this::toModuleDto)
                .collect(Collectors.toList());
    }

    public ModuleDto getModule(String moduleId) {
        CmsModuleEntity entity = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new RuntimeException("Module not found: " + moduleId));
        return toModuleDto(entity);
    }

    public ModuleDto getModuleByName(String moduleName) {
        CmsModuleEntity entity = moduleRepository.findByModuleName(moduleName)
                .orElseThrow(() -> new RuntimeException("Module not found: " + moduleName));
        return toModuleDto(entity);
    }

    @Transactional
    public ModuleDto installModule(InstallModuleRequest request) {
        if (moduleRepository.existsByModuleName(request.getModuleName())) {
            throw new RuntimeException("Module already installed: " + request.getModuleName());
        }

        CmsModuleEntity entity = new CmsModuleEntity();
        entity.setModuleId(UUID.randomUUID().toString());
        entity.setModuleName(request.getModuleName());
        entity.setNiceName(request.getNiceName());
        entity.setVersion(request.getVersion());
        entity.setDescription(request.getDescription());
        entity.setGroupName(request.getGroupName());
        entity.setActionClass(request.getActionClass());
        entity.setAuthorName(request.getAuthorName());
        entity.setAuthorEmail(request.getAuthorEmail());
        entity.setDateInstalled(System.currentTimeMillis());
        entity.setDateCreated(System.currentTimeMillis());
        entity.setIsActive(true);

        if (request.getParameters() != null) {
            entity.setParameters(request.getParameters().toString());
        }
        if (request.getDependencies() != null) {
            entity.setDependencies(String.join(",", request.getDependencies()));
        }
        if (request.getResources() != null) {
            entity.setResources(String.join(",", request.getResources()));
        }

        moduleRepository.save(entity);
        publishEvent("MODULE_INSTALLED", entity.getModuleId(), entity.getModuleName());
        return toModuleDto(entity);
    }

    @Transactional
    public ModuleDto updateModule(String moduleId, InstallModuleRequest request) {
        CmsModuleEntity entity = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new RuntimeException("Module not found: " + moduleId));

        entity.setVersion(request.getVersion());
        if (request.getNiceName() != null) entity.setNiceName(request.getNiceName());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getGroupName() != null) entity.setGroupName(request.getGroupName());
        if (request.getActionClass() != null) entity.setActionClass(request.getActionClass());

        moduleRepository.save(entity);
        publishEvent("MODULE_UPDATED", entity.getModuleId(), entity.getModuleName());
        return toModuleDto(entity);
    }

    @Transactional
    public void deleteModule(String moduleId) {
        CmsModuleEntity entity = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new RuntimeException("Module not found: " + moduleId));

        moduleRepository.delete(entity);
        publishEvent("MODULE_DELETED", moduleId, entity.getModuleName());
    }

    private ModuleDto toModuleDto(CmsModuleEntity entity) {
        ModuleDto dto = new ModuleDto();
        dto.setModuleId(entity.getModuleId());
        dto.setModuleName(entity.getModuleName());
        dto.setNiceName(entity.getNiceName());
        dto.setVersion(entity.getVersion());
        dto.setDescription(entity.getDescription());
        dto.setGroupName(entity.getGroupName());
        dto.setActionClass(entity.getActionClass());
        dto.setAuthorName(entity.getAuthorName());
        dto.setAuthorEmail(entity.getAuthorEmail());
        dto.setDateInstalled(entity.getDateInstalled());
        dto.setDateCreated(entity.getDateCreated());
        dto.setIsActive(entity.getIsActive());

        if (entity.getDependencies() != null && !entity.getDependencies().isEmpty()) {
            dto.setDependencies(List.of(entity.getDependencies().split(",")));
        }
        if (entity.getResources() != null && !entity.getResources().isEmpty()) {
            dto.setResources(List.of(entity.getResources().split(",")));
        }

        return dto;
    }

    private void publishEvent(String eventType, String moduleId, String moduleName) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId", UUID.randomUUID().toString());
        event.put("type", eventType);
        event.put("sourceService", "module-service");
        event.put("moduleId", moduleId);
        event.put("moduleName", moduleName);
        event.put("timestamp", Instant.now().toString());
        kafkaTemplate.send(MODULE_EVENTS_TOPIC, moduleId, event);
    }
}
