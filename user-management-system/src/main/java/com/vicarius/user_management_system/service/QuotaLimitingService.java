package com.vicarius.user_management_system.service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.interceptor.SimpleKey;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vicarius.user_management_system.entity.QuotaResource;
import com.vicarius.user_management_system.entity.QuotaTracking;
import com.vicarius.user_management_system.model.QuotaResponse;
import com.vicarius.user_management_system.model.ResourceType;
import com.vicarius.user_management_system.repository.QuotaResourceRepository;
import com.vicarius.user_management_system.repository.QuotaTrackingRepository;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class QuotaLimitingService {
    private final Map<String, Integer> thresholds = new ConcurrentHashMap<>();
    private final Map<SimpleKey, Map<String, AtomicInteger>> quotaCounts = new ConcurrentHashMap<>();
    private final DatabaseSelector databaseSelector;
    private final QuotaResourceRepository quotaResourceRepository;
    private final QuotaTrackingRepository quotaTrackingRepository;

    @Value(value = "${quota.resource.one.threshold:5}")
    @Getter
    private int quotaResourceOneThreshold;

    @Value(value = "${quota.resource.two.threshold:5}")
    @Getter
    private int quotaResourceTwoThreshold;

    private final String resourceOneId = ResourceType.ONE.getValue();
    private final String resourceTwoId = ResourceType.TWO.getValue();

    @Autowired
    public QuotaLimitingService (DatabaseSelector databaseSelector,
                                 QuotaResourceRepository quotaResourceRepository,
                                 QuotaTrackingRepository quotaTrackingRepository) {
        this.databaseSelector = databaseSelector;
        this.quotaResourceRepository = quotaResourceRepository;
        this.quotaTrackingRepository = quotaTrackingRepository;
    }

    @PostConstruct
    public void initializeThresholds () {
        // Initialize Resource One threshold
        loadQuotaResourceThreshold(resourceOneId, quotaResourceOneThreshold);
        loadQuotaResourceThreshold(resourceTwoId, quotaResourceTwoThreshold);
        // initialize quotaCounts from database if data exists (cache only)
        loadQuotaTrackingFromRepository();
    }

    // non-transactional cache population during startup; not relied upon for correctness
    private void loadQuotaTrackingFromRepository () {
        quotaTrackingRepository.findAll().forEach(tracking -> {
            String resourceTypeValue = tracking.getResourceType();
            String userId = tracking.getUserId();
            int requestCount = tracking.getRequestCount();
            SimpleKey resourceTypeUserIdKey = new SimpleKey(resourceTypeValue, userId);
            quotaCounts.putIfAbsent(resourceTypeUserIdKey, new ConcurrentHashMap<>());
            Map<String, AtomicInteger> userQuotas = quotaCounts.get(resourceTypeUserIdKey);
            userQuotas.put(userId, new AtomicInteger(requestCount));
        });
    }

    // load thresholds from DB if present; safe to call at startup without a transaction
    private void loadQuotaResourceThreshold (String resourceType, int configuredThreshold) {
        Optional<QuotaResource> optionalResourceOne = quotaResourceRepository.findById(resourceType);
        if (optionalResourceOne.isEmpty()) {
            // Create new entry with configured threshold
            QuotaResource resourceOne = new QuotaResource();
            resourceOne.setId(resourceType);
            resourceOne.setBlockingThreshold(configuredThreshold);
            QuotaResource saved = quotaResourceRepository.save(resourceOne);
            log.info("Created new QuotaResource entry for resource {}: {}", resourceType, saved);
            thresholds.put(resourceType, configuredThreshold);
        }
        else {
            // Use existing threshold from database
            QuotaResource quotaResource = optionalResourceOne.get();
            thresholds.put(resourceType, quotaResource.getBlockingThreshold());
        }
    }

    @Transactional
    public boolean resetUserQuota (String userId, ResourceType resourceType) {
        log.info("Resetting quota for userId: {}, resourceType: {}", userId, resourceType);
        String resourceTypeValue = resourceType.getValue();
        try {
            deleteQuotaTracking(userId, resourceTypeValue);
            SimpleKey resourceTypeUserIdKey = new SimpleKey(resourceTypeValue, userId);
            quotaCounts.remove(resourceTypeUserIdKey);
            log.info("QuotaTracking entry deleted for userId: {}, resourceType: {}", userId, resourceType);

            return true;
        }
        catch (RuntimeException e) {
            log.error("Error resetting quota for userId: {}, resourceType: {}: {}", userId, resourceType, e.getMessage());
            return false;
        }
    }

    @Transactional
    public QuotaResponse consumeQuota (String userId, ResourceType resourceType) {
        String resourceTypeValue = resourceType.getValue();

        // read back authoritative value within the same transaction
        Optional<QuotaTracking> optionalTracking = quotaTrackingRepository.findByResourceTypeAndUserId(resourceTypeValue, userId);

        if (optionalTracking.isEmpty() || !optionalTracking.get().isBlocked()
                    && (optionalTracking.get().getRequestCount() + 1) <= thresholds.getOrDefault(resourceTypeValue, 0)) {
            log.info("Consuming quota for userId: {}, resourceType: {}", userId, resourceType);
        }
        else {
            log.warn("UserId: {} is currently blocked due to quota threshold exceeds its limit for resourceType: {}", userId, resourceType);
            int threshold = thresholds.getOrDefault(resourceTypeValue, 0);
            return QuotaResponse.builder()
                                .userId(userId)
                                .remainingQuota(0)
                                .allowed(false)
                                .blocked(true)
                                .operation("ConsumeQuota")
                                .message(String.format("Quota exceeded for resource %s for user %s", resourceType, userId))
                                .threshold(threshold)
                                .databaseUsed(databaseSelector.isMySqlActive() ? "MySQL" : "NotARealDB")
                                .build();
        }

        // perform DB atomic upsert to increment counter
        // we persist attempts (including those exceeding threshold) for correctness
        quotaTrackingRepository.upsertIncrement(resourceTypeValue, userId, false);

        // read back authoritative value within the same transaction
        QuotaTracking tracking = quotaTrackingRepository.findByResourceTypeAndUserId(resourceTypeValue, userId)
                                                        .orElseThrow( () -> new IllegalStateException("Row should exist after upsert"));

        int currentCount = tracking.getRequestCount();
        int threshold = thresholds.getOrDefault(resourceTypeValue, 0);
        boolean isBlocked = currentCount > threshold;
        int remaining = isBlocked ? 0 : (threshold - currentCount);

        // update blocked flag if necessary and save
        if (tracking.isBlocked() != isBlocked) {
            tracking.setBlocked(isBlocked);
            quotaTrackingRepository.save(tracking);
        }
        log.info("QuotaTracking info for userId: {}, resourceType: {}: {} ", userId, resourceType, tracking);

        // update cache entry (best-effort, not authoritative)
        SimpleKey resourceTypeUserIdKey = new SimpleKey(resourceTypeValue, userId);
        quotaCounts.putIfAbsent(resourceTypeUserIdKey, new ConcurrentHashMap<>());
        quotaCounts.get(resourceTypeUserIdKey).put(userId, new AtomicInteger(currentCount));

        return QuotaResponse.builder()
                            .userId(userId)
                            .remainingQuota(remaining)
                            .allowed(!isBlocked)
                            .blocked(isBlocked)
                            .operation("ConsumeQuota")
                            .message(isBlocked ? String.format("Quota exceeded for resource %s for user %s", resourceType, userId)
                                        : String.format("Request allowed. Remaining quota: %d", remaining))
                            .threshold(threshold)
                            .databaseUsed(databaseSelector.isMySqlActive() ? "MySQL" : "NotARealDB")
                            .build();
    }

    // helper - used by tests maybe; keep non-transactional for caller to control
    private QuotaTracking updateQuotaTracking (String userId, String resourceTypeValue, boolean isBlocked, int currentCount) {
        QuotaTracking tracking = quotaTrackingRepository.findByResourceTypeAndUserId(resourceTypeValue, userId).orElseGet( () -> {
            QuotaTracking newTracking = new QuotaTracking();
            newTracking.setResourceType(resourceTypeValue);
            newTracking.setUserId(userId);
            newTracking.setRequestCount(0);
            newTracking.setBlocked(false);
            return newTracking;
        });

        if (!isBlocked) {
            tracking.setRequestCount(currentCount);
            tracking.setBlocked(false);
            quotaTrackingRepository.save(tracking);
        }
        return tracking;
    }

    @Transactional
    public void resetAllQuotaTrackingData () {
        quotaCounts.clear();
        quotaTrackingRepository.deleteAll();
        log.info("Reset all quota tracking data.");
    }

    void deleteQuotaTracking (String userId, String resourceTypeValue) {
        // find and delete the tracking entity to avoid relying on a custom @Modifying delete method
        quotaTrackingRepository.findByResourceTypeAndUserId(resourceTypeValue, userId).ifPresent(quotaTrackingRepository::delete);
    }

    @Transactional
    public void deleteQuotaTrackingForUser (String id) {
        // perform a single DB delete across resource types (efficient single SQL statement)
        int deleted = quotaTrackingRepository.deleteByUserId(id);
        // remove any cache entries related to the user across resource types
        for (ResourceType value : ResourceType.values()) {
            SimpleKey resourceTypeUserIdKey = new SimpleKey(value.getValue(), id);
            quotaCounts.remove(resourceTypeUserIdKey);
        }
        log.info("Deleted {} QuotaTracking rows for userId: {}", deleted, id);
    }
}