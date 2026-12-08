package com.barangayconnect.model;

import java.time.LocalDateTime;

/**
 * A message for one user account. {@code module} and {@code recordRef} point to the
 * related record (for example COMPLAINT / CMP-000012) so the transaction history can show
 * the notifications that belong to a record. {@code recipient} is filled for Admin monitoring.
 */
public record Notification(long id, int userId, String recipient, String title, String message, String module,
                           String recordRef, boolean read, LocalDateTime createdAt, LocalDateTime readAt) {
}
