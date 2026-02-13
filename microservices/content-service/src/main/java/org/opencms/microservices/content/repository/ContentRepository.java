package org.opencms.microservices.content.repository;

import org.opencms.microservices.content.model.CmsContentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ContentRepository extends JpaRepository<CmsContentEntity, String> {
}
