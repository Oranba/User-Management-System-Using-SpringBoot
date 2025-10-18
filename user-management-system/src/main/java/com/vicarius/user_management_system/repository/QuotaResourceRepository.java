package com.vicarius.user_management_system.repository;

import com.vicarius.user_management_system.entity.QuotaResource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface QuotaResourceRepository extends JpaRepository<QuotaResource, String> {
    void deleteById(String id);
}
