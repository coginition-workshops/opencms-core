package org.opencms.microservices.auth.repository;

import org.opencms.microservices.auth.model.CmsGroupEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GroupRepository extends JpaRepository<CmsGroupEntity, String> {

    Optional<CmsGroupEntity> findByGroupName(String groupName);

    @Query("SELECT g FROM CmsGroupEntity g WHERE g.organizationalUnit = :ou")
    List<CmsGroupEntity> findByOrganizationalUnit(@Param("ou") String organizationalUnit);

    @Query("SELECT g FROM CmsGroupEntity g WHERE g.parentGroupId = :parentId")
    List<CmsGroupEntity> findByParentGroupId(@Param("parentId") String parentGroupId);
}
