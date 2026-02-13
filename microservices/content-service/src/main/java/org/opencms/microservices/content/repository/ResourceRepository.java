package org.opencms.microservices.content.repository;

import org.opencms.microservices.content.model.CmsResourceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ResourceRepository extends JpaRepository<CmsResourceEntity, String> {

    @Query("SELECT r FROM CmsResourceEntity r WHERE r.resourceType = :type")
    List<CmsResourceEntity> findByResourceType(@Param("type") Integer resourceType);

    @Query("SELECT r FROM CmsResourceEntity r WHERE r.userCreated = :userId")
    List<CmsResourceEntity> findByUserCreated(@Param("userId") String userId);

    @Query("SELECT r FROM CmsResourceEntity r WHERE r.dateLastModified > :since")
    List<CmsResourceEntity> findModifiedSince(@Param("since") Long since);
}
