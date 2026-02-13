package org.opencms.microservices.content.repository;

import org.opencms.microservices.content.model.CmsResourceLockEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResourceLockRepository extends JpaRepository<CmsResourceLockEntity, String> {

    Optional<CmsResourceLockEntity> findByResourcePath(String resourcePath);

    @Query("SELECT l FROM CmsResourceLockEntity l WHERE l.userId = :userId")
    List<CmsResourceLockEntity> findByUserId(@Param("userId") String userId);

    boolean existsByResourcePath(String resourcePath);

    void deleteByResourcePath(String resourcePath);
}
