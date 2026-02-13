package org.opencms.microservices.publish.repository;

import org.opencms.microservices.publish.model.PublishResourceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PublishResourceRepository extends JpaRepository<PublishResourceEntity, PublishResourceEntity.PublishResourceKey> {

    List<PublishResourceEntity> findByJobId(String jobId);
}
