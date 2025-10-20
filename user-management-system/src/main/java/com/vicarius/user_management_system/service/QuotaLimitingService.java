package com.vicarius.user_management_system.service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.interceptor.SimpleKey;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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

    // @Transactional
    // public QuotaResponse consumeQuota (String userId, ResourceType resourceType) {
    // String resourceTypeValue = resourceType.getValue();
    //
    // // read back authoritative value within the same transaction
    // Optional<QuotaTracking> optionalTracking =
    // quotaTrackingRepository.findByResourceTypeAndUserIdForUpdate(resourceTypeValue, userId);
    // int threshold = thresholds.getOrDefault(resourceTypeValue, 0);
    // if (optionalTracking.isPresent() && isBlocked(optionalTracking.get(), threshold)) {
    // log.warn("UserId: {} is currently blocked due to quota threshold exceeds its limit for
    // resourceType: {}", userId, resourceType);
    // blockUserForResourceType(userId, resourceType, resourceTypeValue);
    // return QuotaResponse.builder()
    // .userId(userId)
    // .remainingQuota(0)
    // .allowed(false)
    // .blocked(true)
    // .operation("ConsumeQuota")
    // .message(String.format("Quota exceeded for resource %s for user %s", resourceType, userId))
    // .threshold(threshold)
    // .databaseUsed(databaseSelector.isMySqlActive() ? "MySQL" : "NotARealDB")
    // .build();
    // }
    //
    // int updated = quotaTrackingRepository.conditionalIncrement(resourceTypeValue, userId, threshold);
    // if (updated == 1) {
    // log.info("Incremented request count for userId: {}, resourceType: {}", userId, resourceType);
    // }
    // else if (optionalTracking.isPresent()) {
    // log.info("Quota threshold reached for userId: {}, resourceType: {}", userId, resourceType);
    // // insert initial since no existing entry
    // blockUserForResourceType(userId, resourceType, resourceTypeValue);
    // }
    // else {
    // log.info("Inserted initial QuotaTracking entry for userId: {}, resourceType: {}", userId,
    // resourceType);
    // //lock and insert initial
    // quotaTrackingRepository.findByResourceTypeAndUserIdForUpdate(resourceTypeValue, userId);
    // updated = quotaTrackingRepository.insertInitial(resourceTypeValue, userId, false);
    // if (updated == 1) {
    // log.info("Inserted unblocked QuotaTracking entry for userId: {}, resourceType: {}", userId,
    // resourceType);
    // }
    // }
    // QuotaTracking tracking = quotaTrackingRepository.findByResourceTypeAndUserId(resourceTypeValue,
    // userId)
    // .orElseThrow( () -> new RuntimeException(String.format("QuotaTracking entry not found after
    // update for userId: %s, resourceType: %s",
    // userId,
    // resourceType)));
    //
    // int currentCount = tracking.getRequestCount();
    // // int threshold = thresholds.getOrDefault(resourceTypeValue, 0);
    // boolean isBlocked = currentCount >= threshold;
    // int remaining = threshold - currentCount;
    //
    // log.info("QuotaTracking info for userId: {}, resourceType: {}: {} ", userId, resourceType,
    // tracking);
    //
    // // update cache entry (best-effort, not authoritative)
    // SimpleKey resourceTypeUserIdKey = new SimpleKey(resourceTypeValue, userId);
    // quotaCounts.putIfAbsent(resourceTypeUserIdKey, new ConcurrentHashMap<>());
    // quotaCounts.get(resourceTypeUserIdKey).put(userId, new AtomicInteger(currentCount));
    //
    // return QuotaResponse.builder()
    // .userId(userId)
    // .remainingQuota(remaining)
    // .allowed(!isBlocked)
    // .blocked(isBlocked)
    // .operation("ConsumeQuota")
    // .message(isBlocked ? String.format("Quota exceeded for resource %s for user %s", resourceType,
    // userId)
    // : String.format("Request allowed. Remaining quota: %d", remaining))
    // .threshold(threshold)
    // .databaseUsed(databaseSelector.isMySqlActive() ? "MySQL" : "NotARealDB")
    // .build();
    // }

    // language: java
    @Transactional
    public QuotaResponse consumeQuota (String userId, ResourceType resourceType) {
        String resourceTypeValue = resourceType.getValue();
        int threshold = thresholds.getOrDefault(resourceTypeValue, 0);
        final int MAX_ATTEMPTS = 3;

        // 1) Try an atomic DB-side conditional increment (updates only when request_count < threshold)
        int updated = quotaTrackingRepository.conditionalIncrement(resourceTypeValue, userId, threshold);
        if (updated == 1) {
            // increment succeeded; read authoritative row and return allowed/remaining
            QuotaTracking tracking = quotaTrackingRepository.findByResourceTypeAndUserId(resourceTypeValue, userId)
                                                            .orElseThrow( () -> new IllegalStateException("Row must exist after successful conditional increment"));
            int currentCount = tracking.getRequestCount();
            // Only consider blocked when count is strictly greater than threshold; equality means this request
            // was allowed up to the threshold.
            boolean blocked = currentCount > threshold;
            int remaining = Math.max(0, threshold - currentCount);

            // update best-effort cache
            SimpleKey cacheKey = new SimpleKey(resourceTypeValue, userId);
            quotaCounts.putIfAbsent(cacheKey, new ConcurrentHashMap<>());
            quotaCounts.get(cacheKey).put(userId, new AtomicInteger(currentCount));

            return QuotaResponse.builder()
                                .userId(userId)
                                .remainingQuota(remaining)
                                .allowed(!blocked)
                                .blocked(blocked)
                                .operation("ConsumeQuota")
                                .message(blocked ? "Quota exceeded" : "Quota consumed")
                                .threshold(threshold)
                                .databaseUsed(databaseSelector.isMySqlActive() ? "MySQL" : "NotARealDB")
                                .build();
        }

        // 2) If conditional increment did not affect a row, either row missing or already at/above
        // threshold.
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            Optional<QuotaTracking> existing = quotaTrackingRepository.findByResourceTypeAndUserId(resourceTypeValue, userId);
            if (existing.isPresent()) {
                QuotaTracking tracking = existing.get();
                int currentCount = tracking.getRequestCount();
                if (currentCount >= threshold) {
                    // already at/over threshold -> blocked, do not increment
                    // ensure blocked flag in DB if needed
                    if (!tracking.isBlocked()) {
                        tracking.setBlocked(true);
                        quotaTrackingRepository.save(tracking);
                    }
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
                else {
                    // race: row exists but conditional increment lost due to concurrency; retry the conditional
                    // increment
                    updated = quotaTrackingRepository.conditionalIncrement(resourceTypeValue, userId, threshold);
                    if (updated == 1) {
                        // succeeded after retry; re-read and return
                        QuotaTracking trackingAfter = quotaTrackingRepository.findByResourceTypeAndUserId(resourceTypeValue, userId)
                                                                             .orElseThrow();
                        int currentCountAfter = trackingAfter.getRequestCount();
                        // again, blocked only if strictly greater than threshold
                        boolean blocked = currentCountAfter > threshold;
                        int remaining = Math.max(0, threshold - currentCountAfter);
                        SimpleKey cacheKey = new SimpleKey(resourceTypeValue, userId);
                        quotaCounts.putIfAbsent(cacheKey, new ConcurrentHashMap<>());
                        quotaCounts.get(cacheKey).put(userId, new AtomicInteger(currentCountAfter));
                        return QuotaResponse.builder()
                                            .userId(userId)
                                            .remainingQuota(remaining)
                                            .allowed(!blocked)
                                            .blocked(blocked)
                                            .operation("ConsumeQuota")
                                            .message(blocked ? "Quota exceeded" : "Quota consumed")
                                            .threshold(threshold)
                                            .databaseUsed(databaseSelector.isMySqlActive() ? "MySQL" : "NotARealDB")
                                            .build();
                    }
                    // else continue retry loop
                }
            }
            else {
                // no row exists -> try to insert initial row with request_count = 1
                boolean initialBlocked = 1 > threshold; // allow equality: if threshold == 1, a count of 1 is allowed
                try {
                    int inserted = quotaTrackingRepository.insertInitial(resourceTypeValue, userId, initialBlocked);
                    if (inserted == 1) {
                        // inserted successfully
                        SimpleKey cacheKey = new SimpleKey(resourceTypeValue, userId);
                        quotaCounts.putIfAbsent(cacheKey, new ConcurrentHashMap<>());
                        quotaCounts.get(cacheKey).put(userId, new AtomicInteger(1));
                        return QuotaResponse.builder()
                                            .userId(userId)
                                            .remainingQuota(Math.max(0, threshold - 1))
                                            .allowed(!initialBlocked)
                                            .blocked(initialBlocked)
                                            .operation("ConsumeQuota")
                                            .message(initialBlocked ? "Quota exceeded" : "Quota consumed")
                                            .threshold(threshold)
                                            .databaseUsed(databaseSelector.isMySqlActive() ? "MySQL" : "NotARealDB")
                                            .build();
                    }
                }
                catch (DataIntegrityViolationException ex) {
                    // possible FK violation (user deleted) or duplicate-key race — if FK assume user not found
                    if (isForeignKeyViolation(ex)) {
                        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
                    }
                    // else duplicate insertion race - retry
                }
            }
        }

        // retries exhausted -> fail fast or return 503/429 depending on policy
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not safely increment quota; try again");
    }

    // helper to map DB exceptions to FK violation (implementation detail left to utility)
    private boolean isForeignKeyViolation (DataIntegrityViolationException ex) {
        Throwable cause = ex.getCause();
        // inspect SQLState or message depending on DB driver (example placeholder)
        return cause != null && cause.getMessage() != null
                    && (cause.getMessage().contains("foreign key") || cause.getMessage().contains("FOREIGN KEY"));
    }

    // private void blockUserForResourceType (String userId, ResourceType resourceType, String
    // resourceTypeValue) {
    // int updated;
    // // lock and block
    // quotaTrackingRepository.findByResourceTypeAndUserIdForUpdate(resourceTypeValue, userId);
    // updated = quotaTrackingRepository.blockByResourceTypeAndUserId(resourceTypeValue, userId);
    // if (updated == 1) {
    // log.info("Inserted blocked QuotaTracking entry for userId: {}, resourceType: {}", userId,
    // resourceType);
    // }
    // }

    private boolean isBlocked (QuotaTracking tracking, int threshold) {
        return tracking.isBlocked() || (tracking.getRequestCount() + 1) > threshold;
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