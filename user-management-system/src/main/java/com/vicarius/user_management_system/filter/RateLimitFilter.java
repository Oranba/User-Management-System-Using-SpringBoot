package com.vicarius.user_management_system.filter;

import java.io.IOException;
import java.security.Principal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;

import com.vicarius.user_management_system.model.QuotaResponse;
import com.vicarius.user_management_system.model.ResourceType;
import com.vicarius.user_management_system.service.QuotaLimitingService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE) // run early in filter chain
public class RateLimitFilter extends OncePerRequestFilter {
    private final QuotaLimitingService quotaLimitingService;

    @Autowired
    public RateLimitFilter (QuotaLimitingService quotaLimitingService) {
        this.quotaLimitingService = quotaLimitingService;
    }

    @Override
    protected void doFilterInternal (HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
                throws ServletException, IOException {
        String userId = extractUserId(request); // from header/JWT/principal
        ResourceType resource = mapRequestToResource(request); // decide ONE/TWO or other

        if (userId == null || resource == null) {
            filterChain.doFilter(request, response);
            return;
        }

        QuotaResponse quotaResponse;
        try {
            quotaResponse = quotaLimitingService.consumeQuota(userId, resource);
        }
        catch (ResponseStatusException ex) {
            // quotaLimitService may throw 503/404 etc; translate as needed
            response.setStatus(ex.getStatusCode().value());
            assert ex.getReason() != null;
            response.getWriter().write(ex.getReason());
            return;
        }
        catch (Exception e) {
            // defensive: on unexpected errors, either allow or fail-open/close per policy
            logger.error("Error checking quota", e);
            filterChain.doFilter(request, response); // fail-open; or set 503 to fail-closed
            return;
        }
        if (!quotaResponse.isAllowed()) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value()); // 429
            response.setContentType("application/json");
            response.getWriter().write("{\"message\":\"" + quotaResponse.getMessage() + "\"}");
            return;
        }
        // allowed -> continue request
        filterChain.doFilter(request, response);

    }

    private ResourceType mapRequestToResource (HttpServletRequest request) {
        String path = request.getRequestURI();
        // example mapping logic
        if (path.startsWith("/api/resource-one")) {
            return ResourceType.ONE;
        }
        if (path.startsWith("/api/resource-two")) {
            return ResourceType.TWO;
        }
        return null; // or a default resource type
    }

    private String extractUserId (HttpServletRequest request) {
        // example: from Authorization header or JWT token or X-User-Id header
        String uid = request.getHeader("X-User-Id");
        if (uid != null) {
            return uid;
        }
        Principal principal = request.getUserPrincipal();
        if (principal != null) {
            return principal.getName();
        }
        return null; // or throw exception if userId is mandatory
    }
}
