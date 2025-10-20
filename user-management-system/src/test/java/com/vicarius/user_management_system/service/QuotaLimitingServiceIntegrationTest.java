package com.vicarius.user_management_system.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.vicarius.user_management_system.entity.QuotaTracking;
import com.vicarius.user_management_system.model.QuotaResponse;
import com.vicarius.user_management_system.model.ResourceType;
import com.vicarius.user_management_system.repository.QuotaTrackingRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
public class QuotaLimitingServiceIntegrationTest {

    @Autowired
    QuotaLimitingService quotaLimitingService;

    @Autowired
    QuotaTrackingRepository quotaTrackingRepository;

    @Test
    public void concurrentConsumeDoesNotExceedThreshold () throws InterruptedException, ExecutionException {
        String userId = "integration-user-1";
        ResourceType resource = ResourceType.ONE;
        int concurrency = 20; // many concurrent attempts
        try (ExecutorService ex = Executors.newFixedThreadPool(10)) {
            List<Callable<QuotaResponse>> tasks = new ArrayList<>();
            for (int i = 0; i < concurrency; i++) {
                tasks.add( () -> quotaLimitingService.consumeQuota(userId, resource));
            }

            List<Future<QuotaResponse>> futures = ex.invokeAll(tasks);
            List<QuotaResponse> responses = new ArrayList<>();
            for (Future<QuotaResponse> f : futures) {
                responses.add(f.get());
            }
            ex.shutdown();

            // verify db row exists and count <= threshold
            QuotaTracking tracking = quotaTrackingRepository.findByResourceTypeAndUserId(resource.getValue(), userId).orElse(null);
            assertNotNull(tracking, "tracking row must exist");
            int count = tracking.getRequestCount();
            int threshold = 5; // matches test resources
            assertTrue(count <= threshold, "Stored counter must not exceed threshold");

            // check number of allowed responses equals stored count
            long allowed = responses.stream().filter(QuotaResponse::isAllowed).count();
            assertEquals(count, allowed, "number of allowed responses should match persisted count");

            // blocked responses should be remaining
            long blocked = responses.stream().filter(QuotaResponse::isBlocked).count();
            assertEquals(concurrency - count, blocked, "blocked responses should be total minus allowed");
        }
    }
}