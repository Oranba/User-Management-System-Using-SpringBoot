package com.vicarius.user_management_system.repository;

import com.vicarius.user_management_system.entity.QuotaTracking;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface QuotaTrackingRepository extends JpaRepository<QuotaTracking, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    default void deleteByResourceTypeAndUserId (String resourceTypeValue, String userId) {
        this.findAll()
            .stream()
            .filter(qt -> resourceTypeValue.equals(qt.getResourceType()) && userId.equals(qt.getUserId()))
            .findFirst()
            .ifPresent(qt -> this.deleteById(qt.getId()));
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    default Optional<QuotaTracking> findByResourceTypeAndUserId (String resourceTypeValue, String userId) {
        return this.findAll()
                   .stream()
                   .filter(qt -> resourceTypeValue.equals(qt.getResourceType()) && userId.equals(qt.getUserId()))
                   .findFirst();
    }
}
