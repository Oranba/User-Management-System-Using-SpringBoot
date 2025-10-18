package com.vicarius.user_management_system.service;

import static org.junit.Assert.*;

import java.util.List;
import java.util.concurrent.*;
import java.util.stream.IntStream;

import org.junit.Test;

import com.vicarius.user_management_system.UserManagementSystemApplicationTests;
import com.vicarius.user_management_system.dao.UserDTO;
import com.vicarius.user_management_system.entity.User;
import com.vicarius.user_management_system.model.QuotaResponse;
import com.vicarius.user_management_system.model.ResourceType;

public class QuotaLimitingServiceTest extends UserManagementSystemApplicationTests {

    @Test
    public void consumeQuotaForUserUntilExceededThreshold () {
        // create test in which quota exceeds threshold
        String userId = "testUser";
        UserDTO userDTO = new UserDTO(userId, "Test User", "Lastname");
        User testingUser = userService.createUser(userDTO);

        try {
            // consume quota resource one until threshold is exceeded
            IntStream.range(0, quotaResourceOneThreshold).forEach(i -> {
                QuotaResponse response = quotaLimitingService.consumeQuota(userId, ResourceType.ONE);
                assertTrue(response.isAllowed());
                assertFalse(response.isBlocked());
                assertEquals(quotaResourceOneThreshold - i - 1, response.getRemainingQuota());
            });
            // next consumption should be blocked
            QuotaResponse blockedResponse = quotaLimitingService.consumeQuota(userId, ResourceType.ONE);
            assertFalse(blockedResponse.isAllowed());
            assertTrue(blockedResponse.isBlocked());
            assertEquals(0, blockedResponse.getRemainingQuota());
        }
        finally {
            // clean up
            if (testingUser != null && userService.isUserExists(testingUser.getId())) {
                userService.deleteUser(testingUser.getId());
            }
        }
    }

    // add new test using multithreading to test thread safety
    @Test
    public void consumeQuotaConcurrently () throws InterruptedException, ExecutionException, TimeoutException {
        String userId = "concurrentUser";
        UserDTO userDTO = new UserDTO(userId, "Test User", "Lastname");
        User testingUser = userService.createUser(userDTO);

        int numberOfThreads = 10;
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch readyLatch = new CountDownLatch(numberOfThreads);

        try (ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads)) {
            // prepare callables
            List<Callable<QuotaResponse>> tasks = IntStream.range(0, quotaResourceTwoThreshold)
                                                           .mapToObj(i -> (Callable<QuotaResponse>) () -> {
                                                               // signal readiness and wait for the starting signal so all threads race
                                                               // simultaneously
                                                               readyLatch.countDown();
                                                               startLatch.await();
                                                               return quotaLimitingService.consumeQuota(userId, ResourceType.TWO);
                                                           })
                                                           .toList();

            // submit all tasks (non-blocking)
            List<Future<QuotaResponse>> futures = tasks.stream().map(executor::submit).toList();

            // wait until all threads are ready
            if (!readyLatch.await(5, TimeUnit.SECONDS)) {
                throw new RuntimeException("Not all worker threads became ready in time");
            }

            // release threads to start consumption
            startLatch.countDown();

            // collect results
            QuotaResponse[] responses = new QuotaResponse[quotaResourceTwoThreshold];
            for (int i = 0; i < futures.size(); i++) {
                // give each future a timeout to avoid indefinite test hangs
                responses[i] = futures.get(i).get(5, TimeUnit.MINUTES);
            }

            long allowedCount = java.util.Arrays.stream(responses, 0, quotaResourceTwoThreshold)
                                                .filter(quotaResponse -> quotaResponse.isAllowed())
                                                .count();

            assertEquals(quotaResourceTwoThreshold, allowedCount);
        }
        finally {
            // clean up
            if (testingUser != null && userService.isUserExists(testingUser.getId())) {
                userService.deleteUser(testingUser.getId());
            }
        }
    }
}