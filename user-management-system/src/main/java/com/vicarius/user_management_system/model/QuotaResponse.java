package com.vicarius.user_management_system.model;

import lombok.*;

/**
 * Response class for quota consumption requests. Handles both MySQL and NotARealDB responses.
 */
@Value
@Data
@AllArgsConstructor
@Builder
public class QuotaResponse {
    // Whether the quota consumption request was allowed
    boolean allowed;

    // Whether the user is blocked from future requests
    boolean blocked;

    // Response message with details
    String message;

    // Which database processed the request (MySQL or NotARealDB)
    String databaseUsed;

    // The operation being performed (ConsumeQuotaResourceOne or ConsumeQuotaResourceTwo)
    String operation;

    // ID of the user making the request
    String userId;

    // Remaining quota for the user (only applicable for MySQL)
    int remainingQuota;

    // The threshold for this resource
    int threshold;
}