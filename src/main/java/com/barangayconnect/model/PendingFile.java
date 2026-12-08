package com.barangayconnect.model;

/** A file chosen in a form that has not been saved yet. Validated by AttachmentService. */
public record PendingFile(String fileName, byte[] data) {

    public int size() {
        return data == null ? 0 : data.length;
    }

    @Override
    public String toString() {
        return fileName;
    }
}
