package com.example.commentbackend.model;

/**
 * What we hand back to the client after successfully storing a comment.
 * The Android app currently ignores the response body (it only checks the
 * HTTP status), but returning this makes the API self-describing and easy
 * to test with curl/Postman.
 */
public class StoredCommentResponse {

    private String id;
    private String transcriptPath;
    private String audioPath; // null if no audio was uploaded
    private long timestamp;

    public StoredCommentResponse(String id, String transcriptPath, String audioPath, long timestamp) {
        this.id = id;
        this.transcriptPath = transcriptPath;
        this.audioPath = audioPath;
        this.timestamp = timestamp;
    }

    public String getId() {
        return id;
    }

    public String getTranscriptPath() {
        return transcriptPath;
    }

    public String getAudioPath() {
        return audioPath;
    }

    public long getTimestamp() {
        return timestamp;
    }
}
