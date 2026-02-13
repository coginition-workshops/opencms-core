package org.opencms.microservices.site.repository;

import org.opencms.microservices.site.model.CmsSiteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SiteRepository extends JpaRepository<CmsSiteEntity, String> {

    Optional<CmsSiteEntity> findBySiteRoot(String siteRoot);

    Optional<CmsSiteEntity> findByServerUrl(String serverUrl);

    boolean existsBySiteRoot(String siteRoot);
}
