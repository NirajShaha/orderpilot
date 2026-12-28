package com.orderpilot.notification.domain;

public enum NotificationStatus {
    PENDING,
    RETRYING,
    SENT,
    DLQ
}