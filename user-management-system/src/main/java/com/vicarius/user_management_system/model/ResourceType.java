package com.vicarius.user_management_system.model;

import lombok.Getter;

public enum ResourceType {
    ONE("ONE"), TWO("TWO");

    @Getter
    private final String value;

    ResourceType (String value) {
        this.value = value;
    }
}
