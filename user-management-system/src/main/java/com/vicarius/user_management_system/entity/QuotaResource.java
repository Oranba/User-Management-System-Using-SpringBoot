package com.vicarius.user_management_system.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@Data
@Entity
@Table(name = "quota_resource")
public class QuotaResource {
    @Id
    String id;

    @Column(nullable = false)
    int blockingThreshold;
}