package org.opencms.microservices.site.repository;

import org.opencms.microservices.site.model.CmsSiteAliasEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SiteAliasRepository extends JpaRepository<CmsSiteAliasEntity, String> {

    List<CmsSiteAliasEntity> findBySiteId(String siteId);

    Optional<CmsSiteAliasEntity> findByAliasUrl(String aliasUrl);
}
