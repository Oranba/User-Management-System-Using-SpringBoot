package com.vicarius.user_management_system.quota;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import com.vicarius.user_management_system.UserManagementSystemApplicationTests;

public class QuotaLimitingServiceTestIT extends UserManagementSystemApplicationTests {

    @Test
    public void testQuotaServiceResourcesThresholdsInitialize() {
        // Implement integration tests for QuotaService here
        assertThat(quotaLimitingService).isNotNull();
        assertThat(quotaLimitingService.getQuotaResourceOneThreshold()).isEqualTo(quotaResourceOneThreshold);
        assertThat(quotaLimitingService.getQuotaResourceTwoThreshold()).isEqualTo(quotaResourceTwoThreshold);
    }
}
