package com.example.commentbackend.controller;

import com.example.commentbackend.model.CommentPayload;
import com.example.commentbackend.model.StoredCommentResponse;
import com.example.commentbackend.service.CommentStorageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Matches the Android client's ApiService:
 *   - uploadCommentWithAudio(): POST multipart/form-data with transcript, timestamp, language, audio
 *   - uploadComment():          POST application/json fallback with { transcript, timestamp, language }
 * Both hit the same path; Spring dispatches by the "consumes" content type.
 */
@RestController
@RequestMapping("/api/comments")
public class CommentController {

    private final CommentStorageService storageService;

    public CommentController(CommentStorageService storageService) {
        this.storageService = storageService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StoredCommentResponse> uploadWithAudio(
            @RequestParam("transcript") String transcript,
            @RequestParam(value = "timestamp", defaultValue = "0") long timestamp,
            @RequestParam(value = "language", required = false) String language,
            @RequestParam(value = "audio", required = false) MultipartFile audio
    ) throws IOException {
        var stored = storageService.save(transcript, timestamp, language, audio);
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(stored));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<StoredCommentResponse> uploadJsonOnly(@Valid @RequestBody CommentPayload payload) throws IOException {
        var stored = storageService.save(payload.getTranscript(), payload.getTimestamp(), payload.getLanguage(), null);
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(stored));
    }

    private StoredCommentResponse toResponse(CommentStorageService.StoredComment stored) {
        return new StoredCommentResponse(
                stored.id(),
                stored.transcriptPath().toString(),
                stored.audioPath() != null ? stored.audioPath().toString() : null,
                stored.timestamp()
        );
    }
}
