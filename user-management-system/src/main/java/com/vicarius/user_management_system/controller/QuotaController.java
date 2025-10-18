package com.vicarius.user_management_system.controller;

import com.vicarius.user_management_system.model.QuotaResponse;
import com.vicarius.user_management_system.model.ResourceType;
import com.vicarius.user_management_system.service.QuotaLimitingService;
import com.vicarius.user_management_system.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/v1/quota")
public class QuotaController {
    private final QuotaLimitingService quotaLimitingService;
    private final UserService userService;

    @Autowired
    public QuotaController (QuotaLimitingService quotaLimitingService, UserService userService){
        this.quotaLimitingService = quotaLimitingService;
        this.userService = userService;
    }

    @PostMapping("/ConsumeQuotaResourceOne")
    public ResponseEntity<QuotaResponse> consumeQuotaOne (@RequestParam String userId) {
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
        validateUserExist(userId);
        QuotaResponse response = quotaLimitingService.consumeQuota(userId, ResourceType.TWO);
        if (response.isBlocked() || !response.isAllowed()) {
            // Quota exceeded: return 429 Too Many Requests
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(response);
        }
        return ResponseEntity.ok(response);
    }

    public void validateUserExist(String userId) {
        if(!userService.isUserExists(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User with id " + userId + " does not exist.");
        }
    }
}