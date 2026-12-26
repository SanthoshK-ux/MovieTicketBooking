package com.moviebooking.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Validates and stores uploaded images (movie posters, food images) on disk under
 * the configured uploads folder and returns a browser-friendly URL path.
 */
@Service
public class FileStorageService {

    private static final List<String> ALLOWED_EXTENSIONS = List.of("jpg", "jpeg", "png", "webp");

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    /**
     * Stores a file in {@code uploads/<subDir>/} and returns its public URL path
     * such as {@code /uploads/movies/uuid.png}. Returns {@code existingUrl} when
     * the optional upload part is empty so previous posters are preserved.
     */
    public String storeImage(MultipartFile file, String subDir, String existingUrl) {
        if (file == null || file.isEmpty()) {
            return existingUrl;
        }
        String original = file.getOriginalFilename();
        if (original == null) {
            original = "";
        }
        int dot = original.lastIndexOf('.');
        String ext = dot >= 0 ? original.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalStateException("Only JPG, JPEG, PNG and WebP images are allowed.");
        }
        String filename = UUID.randomUUID() + "." + ext;
        try {
            Path targetDir = Paths.get(uploadDir, subDir).toAbsolutePath().normalize();
            Files.createDirectories(targetDir);
            Path target = targetDir.resolve(filename);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/" + subDir + "/" + filename;
        } catch (IOException e) {
            throw new IllegalStateException("Could not store uploaded image. Please try again.");
        }
    }
}
