package com.eims.api.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileStorageService {
    private static final Set<String> ALLOWED_CATEGORIES = Set.of("documents", "photos", "leave");
    private static final Set<String> ALLOWED_EXT = Set.of("pdf", "png", "jpg", "jpeg", "webp", "doc", "docx", "txt");

    private final Path rootDir;

    public FileStorageService(@Value("${eis.storage.upload-dir:uploads}") String uploadDir) throws IOException {
        this.rootDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(this.rootDir);
    }

    public StoredFile store(String category, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select a non-empty file to upload.");
        }
        String safeCategory = category == null ? "documents" : category.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_CATEGORIES.contains(safeCategory)) {
            throw new IllegalArgumentException("Invalid upload category.");
        }
        String original = file.getOriginalFilename() == null ? "file" : Paths.get(file.getOriginalFilename()).getFileName().toString();
        String ext = extractExtension(original);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new IllegalArgumentException("Unsupported file format. Allowed: " + String.join(", ", ALLOWED_EXT));
        }
        String cleanBase = original.replaceAll("[^A-Za-z0-9._-]", "_");
        if (cleanBase.length() > 60) {
            cleanBase = cleanBase.substring(cleanBase.length() - 60);
        }
        String storedName = UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "_" + cleanBase;

        try {
            Path dir = rootDir.resolve(safeCategory).normalize();
            Files.createDirectories(dir);
            Path target = dir.resolve(storedName).normalize();
            if (!target.startsWith(dir)) {
                throw new IllegalArgumentException("Invalid file path.");
            }
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return new StoredFile(storedName, original, safeCategory, file.getSize(),
                    "/api/files/view/" + safeCategory + "/" + storedName);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not store uploaded file.", ex);
        }
    }

    public Resource loadAsResource(String category, String filename) {
        String safeCategory = category == null ? "" : category.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_CATEGORIES.contains(safeCategory) || filename == null || filename.contains("..")) {
            throw new IllegalArgumentException("Invalid file reference.");
        }
        try {
            Path dir = rootDir.resolve(safeCategory).normalize();
            Path target = dir.resolve(filename).normalize();
            if (!target.startsWith(dir) || !Files.exists(target)) {
                throw new IllegalArgumentException("File not found.");
            }
            return new UrlResource(target.toUri());
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read file.", ex);
        }
    }

    private static String extractExtension(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "";
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public record StoredFile(String storedName, String originalName, String category, long sizeBytes, String url) {}
}
