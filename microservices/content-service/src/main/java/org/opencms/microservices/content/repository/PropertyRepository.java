package org.opencms.microservices.content.repository;

import org.opencms.microservices.content.model.CmsPropertyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PropertyRepository extends JpaRepository<CmsPropertyEntity, String> {

    @Query("SELECT p FROM CmsPropertyEntity p WHERE p.propertyMappingId = :mappingId")
    List<CmsPropertyEntity> findByPropertyMappingId(@Param("mappingId") String mappingId);

    @Query("SELECT p FROM CmsPropertyEntity p WHERE p.propertyMappingId = :mappingId AND p.propertyMappingType = :mappingType")
    List<CmsPropertyEntity> findByMappingIdAndType(
            @Param("mappingId") String mappingId,
            @Param("mappingType") Integer mappingType);
}
