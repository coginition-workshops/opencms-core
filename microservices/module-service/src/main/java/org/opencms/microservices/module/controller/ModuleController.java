package org.opencms.microservices.module.controller;

import jakarta.validation.Valid;
import org.opencms.microservices.module.dto.InstallModuleRequest;
import org.opencms.microservices.module.dto.ModuleDto;
import org.opencms.microservices.module.service.ModuleManagementService;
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
@RequestMapping("/modules")
public class ModuleController {

    private final ModuleManagementService moduleService;

    public ModuleController(ModuleManagementService moduleService) {
        this.moduleService = moduleService;
    }

    @GetMapping
    public ResponseEntity<List<ModuleDto>> getAllModules() {
        return ResponseEntity.ok(moduleService.getAllModules());
    }

    @GetMapping("/{moduleId}")
    public ResponseEntity<ModuleDto> getModule(@PathVariable String moduleId) {
        return ResponseEntity.ok(moduleService.getModule(moduleId));
    }

    @GetMapping("/by-name")
    public ResponseEntity<ModuleDto> getModuleByName(@RequestParam String name) {
        return ResponseEntity.ok(moduleService.getModuleByName(name));
    }

    @PostMapping
    public ResponseEntity<ModuleDto> installModule(@Valid @RequestBody InstallModuleRequest request) {
        ModuleDto module = moduleService.installModule(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(module);
    }

    @PutMapping("/{moduleId}")
    public ResponseEntity<ModuleDto> updateModule(@PathVariable String moduleId,
                                                    @Valid @RequestBody InstallModuleRequest request) {
        return ResponseEntity.ok(moduleService.updateModule(moduleId, request));
    }

    @DeleteMapping("/{moduleId}")
    public ResponseEntity<Void> deleteModule(@PathVariable String moduleId) {
        moduleService.deleteModule(moduleId);
        return ResponseEntity.noContent().build();
    }
}
