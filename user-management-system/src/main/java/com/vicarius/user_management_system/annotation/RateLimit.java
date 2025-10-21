package com.vicarius.user_management_system.annotation;

import java.lang.annotation.*;

import com.vicarius.user_management_system.model.ResourceType;

@Target({ ElementType.METHOD, ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {
    ResourceType resource();
}
