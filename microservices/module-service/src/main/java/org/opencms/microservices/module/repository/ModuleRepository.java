package org.opencms.microservices.module.repository;

import org.opencms.microservices.module.model.CmsModuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ModuleRepository extends JpaRepository<CmsModuleEntity, String> {

    Optional<CmsModuleEntity> findByModuleName(String moduleName);

    List<CmsModuleEntity> findByGroupName(String groupName);

    List<CmsModuleEntity> findByIsActive(Boolean isActive);

    boolean existsByModuleName(String moduleName);
}
