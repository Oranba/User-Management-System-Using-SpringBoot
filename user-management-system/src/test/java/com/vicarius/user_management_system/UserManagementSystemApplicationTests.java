package com.vicarius.user_management_system;

import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit4.SpringRunner;

import com.vicarius.user_management_system.service.QuotaLimitingService;
import com.vicarius.user_management_system.service.UserService;

@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = AppConfig.class)
@TestPropertySource(locations = "classpath:application.yaml")
public abstract class UserManagementSystemApplicationTests {
    @Autowired
    protected UserService userService;

    @Autowired
    protected QuotaLimitingService quotaLimitingService;

    @Value("${quota.resource.one.threshold}")
    protected int quotaResourceOneThreshold;

    @Value("${quota.resource.two.threshold}")
    protected int quotaResourceTwoThreshold;
}
