package com.vicarius.user_management_system.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.vicarius.user_management_system.model.QuotaResponse;
import com.vicarius.user_management_system.model.ResourceType;
import com.vicarius.user_management_system.service.QuotaLimitingService;
import com.vicarius.user_management_system.service.UserService;

import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/v1/quota")
@Slf4j
public class QuotaController {
    private final QuotaLimitingService quotaLimitingService;
    private final UserService userService;

    @Autowired
    public QuotaController (QuotaLimitingService quotaLimitingService, UserService userService) {
        this.quotaLimitingService = quotaLimitingService;
        this.userService = userService;
    }

    @PostMapping("/ConsumeQuotaResourceOne")
    public ResponseEntity<QuotaResponse> consumeQuotaOne (@RequestParam String userId) {
        log.info("Received request to consume quota for Resource One for user id {}", userId);
        validateUserExist(userId);
        QuotaResponse response = quotaLimitingService.consumeQuota(userId, ResourceType.ONE);
        if (response.isBlocked() || !response.isAllowed()) {
            // Quota exceeded: return 429 Too Many Requests
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(response);
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/ConsumeQuotaResourceTwo")
    public ResponseEntity<QuotaResponse> consumeQuotaTwo (@RequestParam String userId) {
        log.info("Received request to consume quota for Resource Two for user id {}", userId);
        validateUserExist(userId);
        QuotaResponse response = quotaLimitingService.consumeQuota(userId, ResourceType.TWO);
        if (response.isBlocked() || !response.isAllowed()) {
            // Quota exceeded: return 429 Too Many Requests
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(response);
        }
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/ResetQuotaResourceOne")
    public ResponseEntity<String> deleteUserQuotaOne (@RequestParam String userId) {
        log.info("Received request to reset quota for Resource One for user id {}", userId);
        validateUserExist(userId);
        boolean isDeleted = quotaLimitingService.resetUserQuota(userId, ResourceType.ONE);
        if (isDeleted) {
            return ResponseEntity.ok("User quota reset successfully for user id " + userId);
        }
        else {
            // return 404 if no quota records found to delete
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No quota records found to delete for user id " + userId);
        }
    }

    @DeleteMapping("/ResetQuotaResourceTwo")
    public ResponseEntity<String> deleteUserQuotaTwo (@RequestParam String userId) {
        log.info("Received request to reset quota for Resource Two for user id {}", userId);
        validateUserExist(userId);
        boolean isDeleted = quotaLimitingService.resetUserQuota(userId, ResourceType.TWO);
        if (isDeleted) {
            return ResponseEntity.ok("User quota reset successfully for user id " + userId);
        }
        else {
            // return 404 if no quota records found to delete
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No quota records found to delete for user id " + userId);
        }
    }

    // remove all quota tracking
    @DeleteMapping("/ResetAllQuota")
    public ResponseEntity<String> deleteAllQuotaTracking () {
        log.info("Received request to reset all quota tracking for all users");
        quotaLimitingService.resetAllQuotaTrackingData();
        // return NO_CONTENT for delete operation
        return ResponseEntity.status(HttpStatus.NO_CONTENT).body("All quota tracking data has been reset");
    }

    public void validateUserExist (String userId) {
        log.info("Validating existence of user with id {}", userId);
        if (!userService.isUserExists(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User with id " + userId + " does not exist.");
        }
    }
}