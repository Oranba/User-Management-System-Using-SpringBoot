package com.vicarius.user_management_system.aop;

import org.springframework.stereotype.Component;

import com.vicarius.user_management_system.annotation.RateLimit;
import com.vicarius.user_management_system.model.ResourceType;

@Component
public class TestService {

    @RateLimit(resource = ResourceType.ONE)
    public String protectedMethod () {
        return "ok";
    }
}
