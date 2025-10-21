package com.vicarius.user_management_system.controller;

import static org.junit.Assert.*;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.vicarius.user_management_system.UserManagementSystemApplicationTests;
import com.vicarius.user_management_system.dto.UserDTO;
import com.vicarius.user_management_system.entity.User;
import com.vicarius.user_management_system.model.QuotaResponse;

public class QuotaControllerIntegrationTest extends UserManagementSystemApplicationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    public void testConsumeQuotaResourceOne_allowedThenBlocked() {
        String userId = "integrationUserOne";
        UserDTO dto = new UserDTO(userId, "First", "Last");
        User created = userService.createUser(dto);
        try {
            // consume up to threshold -> expect 200 OK
            for (int i = 0; i < quotaResourceOneThreshold; i++) {
                ResponseEntity<QuotaResponse> resp = restTemplate.postForEntity(
                        "http://localhost:" + port + "/v1/quota/ConsumeQuotaResourceOne?userId=" + userId,
                        null,
                        QuotaResponse.class);
                assertEquals(HttpStatus.OK, resp.getStatusCode());
                assertNotNull(resp.getBody());
                assertTrue(resp.getBody().isAllowed());
                assertFalse(resp.getBody().isBlocked());
            }

            // next call should be blocked -> 429
            ResponseEntity<QuotaResponse> blocked = restTemplate.postForEntity(
                    "http://localhost:" + port + "/v1/quota/ConsumeQuotaResourceOne?userId=" + userId,
                    null,
                    QuotaResponse.class);
            assertEquals(HttpStatus.TOO_MANY_REQUESTS, blocked.getStatusCode());
            assertNotNull(blocked.getBody());
            assertFalse(blocked.getBody().isAllowed());
            assertTrue(blocked.getBody().isBlocked());
        } finally {
            if (created != null && userService.isUserExists(created.getId())) {
                userService.deleteUser(created.getId());
            }
        }
    }

    @Test
    public void testConsumeQuotaResourceTwo_allowedThenBlocked() {
        String userId = "integrationUserTwo";
        UserDTO dto = new UserDTO(userId, "First", "Last");
        User created = userService.createUser(dto);
        try {
            for (int i = 0; i < quotaResourceTwoThreshold; i++) {
                ResponseEntity<QuotaResponse> resp = restTemplate.postForEntity(
                        "http://localhost:" + port + "/v1/quota/ConsumeQuotaResourceTwo?userId=" + userId,
                        null,
                        QuotaResponse.class);
                assertEquals(HttpStatus.OK, resp.getStatusCode());
                assertNotNull(resp.getBody());
                assertTrue(resp.getBody().isAllowed());
                assertFalse(resp.getBody().isBlocked());
            }

            ResponseEntity<QuotaResponse> blocked = restTemplate.postForEntity(
                    "http://localhost:" + port + "/v1/quota/ConsumeQuotaResourceTwo?userId=" + userId,
                    null,
                    QuotaResponse.class);
            assertEquals(HttpStatus.TOO_MANY_REQUESTS, blocked.getStatusCode());
            assertNotNull(blocked.getBody());
            assertFalse(blocked.getBody().isAllowed());
            assertTrue(blocked.getBody().isBlocked());
        } finally {
            if (created != null && userService.isUserExists(created.getId())) {
                userService.deleteUser(created.getId());
            }
        }
    }

    @Test
    public void testConsumeQuota_missingUser_returns404() {
        String userId = "nonExistingUser123";
        ResponseEntity<String> resp = restTemplate.postForEntity(
                "http://localhost:" + port + "/v1/quota/ConsumeQuotaResourceOne?userId=" + userId,
                null,
                String.class);
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
    }
}

