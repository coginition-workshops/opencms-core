package org.opencms.microservices.publish.repository;

import org.opencms.microservices.publish.model.PublishJobEntity;
import org.opencms.microservices.publish.model.PublishJobEntity.JobState;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PublishJobRepository extends JpaRepository<PublishJobEntity, String> {

    List<PublishJobEntity> findByJobStateOrderByDateCreatedAsc(JobState state);

    List<PublishJobEntity> findByJobStateIn(List<JobState> states);

    @Query("SELECT j FROM PublishJobEntity j WHERE j.jobState IN ('QUEUED', 'RUNNING') ORDER BY j.dateCreated ASC")
    List<PublishJobEntity> findActiveJobs();

    Page<PublishJobEntity> findByJobStateOrderByDateFinishedDesc(JobState state, Pageable pageable);

    @Query("SELECT j FROM PublishJobEntity j WHERE j.userId = :userId ORDER BY j.dateCreated DESC")
    List<PublishJobEntity> findByUserId(@Param("userId") String userId);
}
