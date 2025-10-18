package com.vicarius.user_management_system.service;

import org.springframework.stereotype.Component;
import java.time.LocalTime;

@Component
public class DatabaseSelector {
    // MySQL active from 00:00 (inclusive) to 18:00 (exclusive)
    public boolean isMySqlActive() {
        LocalTime now = LocalTime.now();
        return now.getHour() < 18; // 0..17 => MySQL, 18..23 => NotARealDB
    }
}