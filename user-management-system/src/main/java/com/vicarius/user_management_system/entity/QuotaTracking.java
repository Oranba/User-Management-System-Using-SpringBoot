package com.vicarius.user_management_system.entity;

import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "quota_tracking", uniqueConstraints = @UniqueConstraint(columnNames = { "resource_type", "user_id" }))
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