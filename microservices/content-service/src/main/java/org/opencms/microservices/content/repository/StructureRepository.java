package org.opencms.microservices.content.repository;

import org.opencms.microservices.content.model.CmsStructureEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StructureRepository extends JpaRepository<CmsStructureEntity, String> {

    Optional<CmsStructureEntity> findByResourcePath(String resourcePath);

    @Query("SELECT s FROM CmsStructureEntity s WHERE s.parentId = :parentId")
    List<CmsStructureEntity> findByParentId(@Param("parentId") String parentId);

    @Query("SELECT s FROM CmsStructureEntity s WHERE s.resourceId = :resourceId")
    List<CmsStructureEntity> findByResourceId(@Param("resourceId") String resourceId);

    @Query("SELECT s FROM CmsStructureEntity s WHERE s.resourcePath LIKE :pathPrefix%")
    List<CmsStructureEntity> findByResourcePathStartingWith(@Param("pathPrefix") String pathPrefix);

    boolean existsByResourcePath(String resourcePath);
}
