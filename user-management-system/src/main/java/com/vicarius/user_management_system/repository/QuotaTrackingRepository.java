package com.vicarius.user_management_system.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import com.vicarius.user_management_system.entity.QuotaTracking;

import jakarta.persistence.LockModeType;

@Repository
public interface QuotaTrackingRepository extends JpaRepository<QuotaTracking, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    default void deleteByResourceTypeAndUserId (String resourceTypeValue, String userId) {
        Optional<QuotaTracking> byResourceTypeAndUserId = findByResourceTypeAndUserId(resourceTypeValue, userId);
        if (byResourceTypeAndUserId.isPresent()) {
            this.deleteById(byResourceTypeAndUserId.get().getId());
            // verify deletion
            Optional<QuotaTracking> verifyDeletion = findByResourceTypeAndUserId(resourceTypeValue, userId);
            if (verifyDeletion.isPresent()) {
                throw new RuntimeException("Failed to delete QuotaTracking for resourceType: " + resourceTypeValue + " and userId: "
                            + userId);
            }
        }
        else {
            // throw exception if not found
            throw new RuntimeException("QuotaTracking not found for resourceType: " + resourceTypeValue + " and userId: " + userId);
        }
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    default Optional<QuotaTracking> findByResourceTypeAndUserId (String resourceTypeValue, String userId) {
        return this.findAll()
                   .stream()
                   .filter(qt -> resourceTypeValue.equals(qt.getResourceType()) && userId.equals(qt.getUserId()))
                   .findFirst();
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    default void deleteByResourceType (String resourceTypeValue) {
        this.findAll().stream().filter(qt -> resourceTypeValue.equals(qt.getResourceType())).forEach(qt -> this.deleteById(qt.getId()));
    }
}
