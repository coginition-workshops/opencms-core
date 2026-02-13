package org.opencms.microservices.auth.repository;

import org.opencms.microservices.auth.model.CmsGroupUserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GroupUserRepository extends JpaRepository<CmsGroupUserEntity, CmsGroupUserEntity.GroupUserKey> {

    @Query("SELECT gu FROM CmsGroupUserEntity gu WHERE gu.userId = :userId")
    List<CmsGroupUserEntity> findByUserId(@Param("userId") String userId);

    @Query("SELECT gu FROM CmsGroupUserEntity gu WHERE gu.groupId = :groupId")
    List<CmsGroupUserEntity> findByGroupId(@Param("groupId") String groupId);

    boolean existsByGroupIdAndUserId(String groupId, String userId);
}
