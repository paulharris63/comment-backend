package com.example.commentbackend.model;

import jakarta.validation.constraints.NotBlank;

/**
 * Mirrors the Android app's CommentPayload — used for the JSON-only fallback
 * upload (no audio file attached).
 */
public class CommentPayload {

    @NotBlank
    private String transcript;

    private long timestamp;

    private String language;

    public CommentPayload() {
        // required for Jackson deserialization
    }

    public String getTranscript() {
        return transcript;
    }

    public void setTranscript(String transcript) {
        this.transcript = transcript;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }
}
