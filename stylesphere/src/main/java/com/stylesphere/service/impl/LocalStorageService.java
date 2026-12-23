package com.stylesphere.service.impl;

import com.stylesphere.service.StorageService;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

/**
 * Local disk implementation of StorageService.
 * Validates MIME type, magic bytes, file size (max 5 MB), uses UUID filenames,
 * and enforces path-traversal protection.
 */
@Service
public class LocalStorageService implements StorageService {

    public static final String LOCAL_URL_PREFIX = "/uploads/";
    public static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024; // 5 MB

    private static final Logger log = LoggerFactory.getLogger(LocalStorageService.class);

    private static final Map<String, String> ALLOWED_CONTENT_TYPES = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );

    private final Path rootDir;

    public LocalStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.rootDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public String store(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Image file must not be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new MaxUploadSizeExceededException(MAX_FILE_SIZE_BYTES);
        }

        String contentType = file.getContentType();
        String extension = contentType != null ? ALLOWED_CONTENT_TYPES.get(contentType.toLowerCase()) : null;
        if (extension == null) {
            throw new IllegalArgumentException("Only JPEG, PNG, and WebP images are allowed");
        }

        if (!hasValidMagicBytes(file, contentType.toLowerCase())) {
            throw new IllegalArgumentException("File content does not match a valid JPEG, PNG, or WebP image");
        }

        String safeFolder = sanitizeFolder(folder);
        String filename = UUID.randomUUID() + extension;

        Path targetDir = rootDir.resolve(safeFolder).normalize();
        if (!targetDir.startsWith(rootDir)) {
            throw new IllegalArgumentException("Invalid upload folder");
        }

        Path targetFile = targetDir.resolve(filename).normalize();
        if (!targetFile.startsWith(targetDir)) {
            throw new IllegalArgumentException("Invalid upload path");
        }

        try {
            Files.createDirectories(targetDir);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store uploaded image", e);
        }

        return LOCAL_URL_PREFIX + safeFolder + "/" + filename;
    }

    @Override
    public void deleteByUrl(String fileUrl) {
        if (fileUrl == null || !fileUrl.startsWith(LOCAL_URL_PREFIX)) {
            return;
        }

        String relativePath = fileUrl.substring(LOCAL_URL_PREFIX.length());
        if (relativePath.contains("\\") || relativePath.contains("..")) {
            log.warn("Blocked unsafe path in deleteByUrl: {}", fileUrl);
            return;
        }
        Path targetFile = rootDir.resolve(relativePath).normalize();
        if (!targetFile.startsWith(rootDir)) {
            log.warn("Blocked attempt to delete path outside upload root: {}", fileUrl);
            return;
        }

        try {
            Files.deleteIfExists(targetFile);
        } catch (IOException e) {
            log.warn("Could not delete old image file: {}", targetFile, e);
        }
    }

    private String sanitizeFolder(String folder) {
        if (folder == null || folder.isBlank() || !folder.matches("[a-zA-Z0-9_-]+")) {
            throw new IllegalArgumentException("Invalid upload folder");
        }
        return folder;
    }

    private boolean hasValidMagicBytes(MultipartFile file, String contentType) {
        byte[] header = new byte[12];
        int bytesRead;
        try (InputStream in = file.getInputStream()) {
            bytesRead = in.read(header);
        } catch (IOException e) {
            return false;
        }

        return switch (contentType) {
            case "image/jpeg" -> bytesRead >= 3
                    && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            case "image/png" -> bytesRead >= 8
                    && (header[0] & 0xFF) == 0x89
                    && header[1] == 0x50 // P
                    && header[2] == 0x4E // N
                    && header[3] == 0x47 // G
                    && header[4] == 0x0D
                    && header[5] == 0x0A
                    && header[6] == 0x1A
                    && header[7] == 0x0A;
            case "image/webp" -> bytesRead >= 12
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
            default -> false;
        };
    }
}
