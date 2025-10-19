package com.vicarius.user_management_system.service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.interceptor.SimpleKey;
import org.springframework.stereotype.Service;

import com.vicarius.user_management_system.entity.QuotaResource;
import com.vicarius.user_management_system.entity.QuotaTracking;
import com.vicarius.user_management_system.model.QuotaResponse;
import com.vicarius.user_management_system.model.ResourceType;
import com.vicarius.user_management_system.repository.QuotaResourceRepository;
import com.vicarius.user_management_system.repository.QuotaTrackingRepository;

import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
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
        // initialize quotaCounts from database if data exists
        loadQuotaTrackingFromRepository();
    }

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

    private void loadQuotaResourceThreshold (String resourceType, int configuredThreshold) {
        Optional<QuotaResource> optionalResourceOne = quotaResourceRepository.findById(resourceType);
        if (optionalResourceOne.isEmpty()) {
            // Create new entry with configured threshold
            QuotaResource resourceOne = new QuotaResource();
            resourceOne.setId(resourceType);
            resourceOne.setBlockingThreshold(configuredThreshold);
            QuotaResource saved = quotaResourceRepository.save(resourceOne);
            log.info("Created new QuotaResource entry for Resource One: {}", saved);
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
        log.info("Handling request for consuming quota for userId: {}, resourceType: {}", userId, resourceType);
        String resourceTypeValue = resourceType.getValue();
        SimpleKey resourceTypeUserIdKey = new SimpleKey(resourceTypeValue, userId);
        quotaCounts.putIfAbsent(resourceTypeUserIdKey, new ConcurrentHashMap<>());
        Map<String, AtomicInteger> userQuotas = quotaCounts.get(resourceTypeUserIdKey);
        AtomicInteger count = userQuotas.computeIfAbsent(userId, k -> new AtomicInteger(0));

        int currentCount = count.incrementAndGet();
        int threshold = thresholds.get(resourceTypeValue);
        boolean isBlocked = currentCount > threshold;
        int remainingQuota = currentCount > threshold ? 0 : threshold - currentCount;

        // Update QuotaTracking in the database
        QuotaTracking quotaTracking = updateQuotaTracking(userId, resourceTypeValue, isBlocked, currentCount);
        log.info("QuotaTracking info for userId: {}, resourceType: {}: {} ", userId, resourceType, quotaTracking);

        return QuotaResponse.builder()
                            .userId(userId)
                            .remainingQuota(isBlocked ? 0 : remainingQuota)
                            .allowed(!isBlocked)
                            .blocked(isBlocked)
                            .operation("ConsumeQuota")
                            .message(isBlocked ? String.format("Quota exceeded for resource %s for user %s", resourceType, userId)
                                        : String.format("Request allowed. Remaining quota: %d", remainingQuota))
                            .threshold(threshold)
                            .databaseUsed(databaseSelector.isMySqlActive() ? "MySQL" : "NotARealDB")
                            .build();
    }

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

    @Transactional
    private void deleteQuotaTracking (String userId, String resourceTypeValue) {
        quotaTrackingRepository.deleteByResourceTypeAndUserId(resourceTypeValue, userId);
    }
}