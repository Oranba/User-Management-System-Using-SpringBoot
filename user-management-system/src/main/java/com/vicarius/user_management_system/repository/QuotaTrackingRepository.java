package com.vicarius.user_management_system.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.vicarius.user_management_system.entity.QuotaTracking;

import jakarta.persistence.LockModeType;

@Repository
public interface QuotaTrackingRepository extends JpaRepository<QuotaTracking, Long> {

    // Derived finder (no locking)
    Optional<QuotaTracking> findByResourceTypeAndUserId (String resourceType, String userId);

    @Modifying(clearAutomatically = true)
    @Query(value = "UPDATE quota_tracking SET request_count = request_count + 1 "
                + "WHERE resource_type = :resourceType AND user_id = :userId AND request_count < :threshold", nativeQuery = true)
    int conditionalIncrement (@Param("resourceType") String resourceType,
                              @Param("userId") String userId,
                              @Param("threshold") int threshold);

    @Modifying(clearAutomatically = true)
    @Query(value = "INSERT INTO quota_tracking (resource_type, user_id, request_count, blocked) "
                + "VALUES (:resourceType, :userId, 1, :blocked) "
                + "ON DUPLICATE KEY UPDATE request_count = request_count", nativeQuery = true)
    int insertInitial (@Param("resourceType") String resourceType, @Param("userId") String userId, @Param("blocked") boolean blocked);

    @Modifying(clearAutomatically = true)
    @Query(value = "UPDATE quota_tracking SET blocked = true "
                + "WHERE resource_type = :resourceType AND user_id = :userId", nativeQuery = true)
    int blockByResourceTypeAndUserId (@Param("resourceType") String resourceType, @Param("userId") String userId);

    // Pessimistic lock finder for read-modify-write flows
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from QuotaTracking q where q.resourceType = :resourceType and q.userId = :userId")
    Optional<QuotaTracking> findByResourceTypeAndUserIdForUpdate (@Param("resourceType") String resourceType,
                                                                  @Param("userId") String userId);

    // Delete by resourceType and userId
    @Modifying(clearAutomatically = true)
    @Query("delete from QuotaTracking q where q.resourceType = :resourceType and q.userId = :userId")
    int deleteByResourceTypeAndUserId (@Param("resourceType") String resourceType, @Param("userId") String userId);

    // Delete all entries for a resource type
    @Modifying(clearAutomatically = true)
    @Query("delete from QuotaTracking q where q.resourceType = :resourceType")
    int deleteByResourceType (@Param("resourceType") String resourceType);

    // Delete all entries for a user across resource types
    @Modifying
    @Query("delete from QuotaTracking q where q.userId = :userId")
    int deleteByUserId (@Param("userId") String userId);
}
