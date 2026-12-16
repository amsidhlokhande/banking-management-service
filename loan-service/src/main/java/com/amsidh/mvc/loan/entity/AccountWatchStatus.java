package com.amsidh.mvc.loan.entity;

/**
 * Watch flag updated asynchronously from account-service Kafka status events.
 */
public enum AccountWatchStatus {
    NORMAL,
    ACCOUNT_DORMANT_ALERT
}
