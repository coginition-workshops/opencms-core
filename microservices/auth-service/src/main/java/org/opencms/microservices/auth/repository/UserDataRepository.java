package org.opencms.microservices.auth.repository;

import org.opencms.microservices.auth.model.CmsUserDataEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserDataRepository extends JpaRepository<CmsUserDataEntity, CmsUserDataEntity.UserDataKey> {

    @Query("SELECT ud FROM CmsUserDataEntity ud WHERE ud.userId = :userId")
    List<CmsUserDataEntity> findByUserId(@Param("userId") String userId);

    @Query("SELECT ud FROM CmsUserDataEntity ud WHERE ud.userId = :userId AND ud.dataKey = :key")
    Optional<CmsUserDataEntity> findByUserIdAndDataKey(
            @Param("userId") String userId,
            @Param("key") String dataKey);
}
