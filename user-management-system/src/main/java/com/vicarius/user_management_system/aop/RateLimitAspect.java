package com.vicarius.user_management_system.aop;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import com.vicarius.user_management_system.annotation.RateLimit;
import com.vicarius.user_management_system.model.QuotaResponse;
import com.vicarius.user_management_system.model.ResourceType;
import com.vicarius.user_management_system.service.QuotaLimitingService;

import lombok.extern.slf4j.Slf4j;

@Aspect
@Component
@Slf4j
public class RateLimitAspect {

    private final QuotaLimitingService quotaLimitingService;

    @Autowired
    public RateLimitAspect (QuotaLimitingService quotaLimitingService) {
        this.quotaLimitingService = quotaLimitingService;
    }

    @Around("@annotation(com.vicarius.user_management_system.annotation.RateLimit) || @within(com.vicarius.user_management_system.annotation.RateLimit)")
    public Object aroundRateLimit (ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        Method method = sig.getMethod();
        RateLimit rateLimit = method.getAnnotation(RateLimit.class);
        if (rateLimit == null) {
            // try class-level
            rateLimit = pjp.getTarget().getClass().getAnnotation(RateLimit.class);
        }
        if (rateLimit == null) {
            return pjp.proceed();
        }

        ResourceType resource = rateLimit.resource();

        // extract user id from security context — tests should populate Authentication
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String userId = auth != null ? auth.getName() : extractUserIdFromMethodParams(method.getParameters(), pjp.getArgs());

        if (userId == null) {
            // no user found; default policy: allow (or change to block)
            log.debug("No authenticated user found for rate limiting; proceeding without check.");
            return pjp.proceed();
        }

        QuotaResponse qr;
        try {
            qr = quotaLimitingService.consumeQuota(userId, resource);
        }
        catch (ResponseStatusException ex) {
            // map downstream statuses
            throw ex;
        }
        catch (Exception e) {
            log.error("Error while checking quota for user {} and resource {}", userId, resource, e);
            // fail-open: allow if quota service is unavailable. Alternatively, throw 503.
            return pjp.proceed();
        }

        if (!qr.isAllowed()) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, qr.getMessage());
        }

        return pjp.proceed();
    }

    private String extractUserIdFromMethodParams (Parameter[] parameters, Object[] args) {
        String userId = null;
        for (int i = 0; i < parameters.length; i++) {
            RequestParam requestParam = parameters[i].getAnnotation(RequestParam.class);
            if (requestParam != null && "userId".equals(requestParam.name())) {
                String name = requestParam.value().isEmpty() ? parameters[i].getName() : requestParam.value();
                if ("userId".equals(name)) {
                    userId = String.valueOf(args[i]);
                    break;
                }
            }

        }
        return userId;
    }
}
