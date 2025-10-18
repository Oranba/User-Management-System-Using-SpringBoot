package com.vicarius.user_management_system.controller;

import com.vicarius.user_management_system.model.ResourceType;
import com.vicarius.user_management_system.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.vicarius.user_management_system.service.QuotaLimitingService;
import com.vicarius.user_management_system.model.QuotaResponse;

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
        return ResponseEntity.ok(response);
    }

    @PostMapping("/ConsumeQuotaResourceTwo")
    public ResponseEntity<QuotaResponse> consumeQuotaTwo (@RequestParam String userId) {
        validateUserExist(userId);
        QuotaResponse response = quotaLimitingService.consumeQuota(userId, ResourceType.TWO);
        return ResponseEntity.ok(response);
    }

    public void validateUserExist(String userId) {
        if(!userService.isUserExists(userId)) {
            throw new IllegalArgumentException("User with id " + userId + " does not exist.");
        }
    }
}