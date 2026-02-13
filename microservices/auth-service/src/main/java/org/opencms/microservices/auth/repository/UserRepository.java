package org.opencms.microservices.auth.repository;

import org.opencms.microservices.auth.model.CmsUserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<CmsUserEntity, String> {

    Optional<CmsUserEntity> findByUserName(String userName);

    @Query("SELECT u FROM CmsUserEntity u WHERE u.organizationalUnit = :ou")
    List<CmsUserEntity> findByOrganizationalUnit(@Param("ou") String organizationalUnit);

    @Query("SELECT u FROM CmsUserEntity u WHERE u.email = :email")
    Optional<CmsUserEntity> findByEmail(@Param("email") String email);

    boolean existsByUserName(String userName);
}
