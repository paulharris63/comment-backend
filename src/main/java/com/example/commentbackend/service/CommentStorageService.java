package com.example.commentbackend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class CommentStorageService {

    private static final Logger log = LoggerFactory.getLogger(CommentStorageService.class);
    private static final DateTimeFormatter DAY_FOLDER_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);

    private final Path storageRoot;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    public CommentStorageService(@Value("${comment.storage.location}") String storageLocation) {
        this.storageRoot = Paths.get(storageLocation).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(storageRoot);
            log.info("Storing comments under: {}", storageRoot);
        } catch (IOException e) {
            throw new IllegalStateException("Could not create storage directory: " + storageRoot, e);
        }
    }

    public record StoredComment(String id, Path transcriptPath, Path audioPath, long timestamp) {}

    /**
     * Persists a transcript plus optional audio file as:
     *   {storageRoot}/{yyyy-MM-dd}/{timestamp}-{id}/transcript.txt
     *   {storageRoot}/{yyyy-MM-dd}/{timestamp}-{id}/metadata.json
     *   {storageRoot}/{yyyy-MM-dd}/{timestamp}-{id}/audio.<ext>   (only if audio present)
     */
    public StoredComment save(String transcript, long timestamp, String language, MultipartFile audio) throws IOException {
        String id = UUID.randomUUID().toString();
        long effectiveTimestamp = timestamp > 0 ? timestamp : Instant.now().toEpochMilli();

        String dayFolder = DAY_FOLDER_FORMAT.format(Instant.ofEpochMilli(effectiveTimestamp));
        Path commentDir = storageRoot.resolve(dayFolder).resolve(effectiveTimestamp + "-" + id);
        Files.createDirectories(commentDir);

        Path transcriptPath = commentDir.resolve("transcript.txt");
        Files.writeString(transcriptPath, transcript == null ? "" : transcript, StandardCharsets.UTF_8);

        Path audioPath = null;
        if (audio != null && !audio.isEmpty()) {
            String extension = extractExtension(audio.getOriginalFilename()).orElse("m4a");
            audioPath = commentDir.resolve("audio." + extension);
            audio.transferTo(audioPath);
        }

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("id", id);
        metadata.put("timestamp", effectiveTimestamp);
        metadata.put("language", language);
        metadata.put("transcriptFile", transcriptPath.getFileName().toString());
        metadata.put("audioFile", audioPath != null ? audioPath.getFileName().toString() : null);
        metadata.put("receivedAt", Instant.now().toString());

        Path metadataPath = commentDir.resolve("metadata.json");
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(metadataPath.toFile(), metadata);

        log.info("Saved comment {} ({} chars transcript, audio={})",
                id, transcript == null ? 0 : transcript.length(), audioPath != null);

        return new StoredComment(id, transcriptPath, audioPath, effectiveTimestamp);
    }

    /**
     * Only keep a small, known-safe set of extensions from the client-supplied
     * filename — never trust it directly, to avoid path traversal or weird names.
     */
    private java.util.Optional<String> extractExtension(String originalFilename) {
        if (!StringUtils.hasText(originalFilename)) {
            return java.util.Optional.empty();
        }
        String cleaned = originalFilename.replaceAll("[^a-zA-Z0-9._-]", "");
        int dotIndex = cleaned.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == cleaned.length() - 1) {
            return java.util.Optional.empty();
        }
        String ext = cleaned.substring(dotIndex + 1).toLowerCase();
        return ext.matches("[a-z0-9]{1,5}") ? java.util.Optional.of(ext) : java.util.Optional.empty();
    }
}
