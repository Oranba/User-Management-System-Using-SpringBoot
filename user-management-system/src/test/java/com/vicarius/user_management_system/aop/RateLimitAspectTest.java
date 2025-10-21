package com.vicarius.user_management_system.aop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import com.vicarius.user_management_system.model.QuotaResponse;
import com.vicarius.user_management_system.model.ResourceType;
import com.vicarius.user_management_system.service.QuotaLimitingService;

@SpringBootTest
public class RateLimitAspectTest {

    private final String userId = "test-user";
    @Autowired
    private TestService testService;
    @MockBean
    private QuotaLimitingService quotaLimitingService;

    @BeforeEach
    void setup () {
        Authentication auth = new UsernamePasswordAuthenticationToken(userId, null);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @AfterEach
    void teardown () {
        SecurityContextHolder.clearContext();
    }

    @Test
    void whenQuotaAllowed_methodExecutes () {
        QuotaResponse allowed = QuotaResponse.builder()
                                             .userId(userId)
                                             .allowed(true)
                                             .blocked(false)
                                             .remainingQuota(4)
                                             .message("ok")
                                             .operation("ConsumeQuota")
                                             .threshold(5)
                                             .databaseUsed("NotARealDB")
                                             .build();

        when(quotaLimitingService.consumeQuota(eq(userId), eq(ResourceType.ONE))).thenReturn(allowed);

        String result = testService.protectedMethod();
        assertThat(result).isEqualTo("ok");
        verify(quotaLimitingService).consumeQuota(eq(userId), eq(ResourceType.ONE));
    }

    @Test
    void whenQuotaBlocked_aspectThrows429 () {
        QuotaResponse blocked = QuotaResponse.builder()
                                             .userId(userId)
                                             .allowed(false)
                                             .blocked(true)
                                             .remainingQuota(0)
                                             .message("blocked")
                                             .operation("ConsumeQuota")
                                             .threshold(5)
                                             .databaseUsed("NotARealDB")
                                             .build();

        when(quotaLimitingService.consumeQuota(eq(userId), eq(ResourceType.ONE))).thenReturn(blocked);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> testService.protectedMethod());
        assertThat(ex.getStatusCode()).isEqualTo(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS);
        assertThat(ex.getReason()).isEqualTo("blocked");
        verify(quotaLimitingService).consumeQuota(eq(userId), eq(ResourceType.ONE));
    }
}
