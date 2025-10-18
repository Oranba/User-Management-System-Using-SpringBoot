package com.vicarius.user_management_system.entity;

import com.vicarius.user_management_system.model.ResourceType;
import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "quota_tracking")
public class QuotaTracking {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "resource_type")
    private String resourceType; // ONE or TWO
    @Column(name = "user_id")
    private String userId;
    @Column(name = "request_count")
    private int requestCount;
    @Column(name = "blocked")
    private boolean blocked;
}