package com.vicarius.user_management_system.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response class for quota consumption requests. Handles both MySQL and NotARealDB responses.
 */

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuotaResponse {
    // Whether the quota consumption request was allowed
    private boolean allowed;

    // Whether the user is blocked from future requests
    private boolean blocked;

    // Response message with details
    private String message;

    // Which database processed the request (MySQL or NotARealDB)
    private String databaseUsed;

    // The operation being performed (ConsumeQuotaResourceOne or ConsumeQuotaResourceTwo)
    private String operation;

    // ID of the user making the request
    private String userId;

    // Remaining quota for the user (only applicable for MySQL)
    private int remainingQuota;

    // The threshold for this resource
    private int threshold;
}