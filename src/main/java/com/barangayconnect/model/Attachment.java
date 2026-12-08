package com.barangayconnect.model;

import java.time.LocalDateTime;

/** Metadata of an uploaded file. The bytes are loaded separately, only when opened. */
public record Attachment(int id, String module, Integer recordId, String fileName, String contentType,
                         int sizeBytes, Integer uploadedBy, LocalDateTime createdAt) {

    public boolean isImage() {
        return contentType != null && contentType.startsWith("image/");
    }

    /** Size for display, for example "1.2 MB" or "340 KB". */
    public String displaySize() {
        return sizeBytes >= 1024 * 1024 ? String.format("%.1f MB", sizeBytes / (1024.0 * 1024))
                : Math.max(1, sizeBytes / 1024) + " KB";
    }

    @Override
    public String toString() {
        return fileName + " (" + displaySize() + ")";
    }
}
