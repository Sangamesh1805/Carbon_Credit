package com.carboncredit.entity.enums;

/**
 * Lifecycle status of a monthly settlement.
 */
public enum SettlementStatus {
    PENDING,
    CALCULATED,
    SURPLUS,
    ISSUANCE_PENDING,
    ISSUED,
    ISSUANCE_FAILED,
    CREDIT_REQUIRED,
    PARTIALLY_RESOLVED,
    RESOLVED
}
