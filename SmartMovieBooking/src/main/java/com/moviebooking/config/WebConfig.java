package com.moviebooking.config;

import jakarta.annotation.PostConstruct;
import org.springframework.lang.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Exposes the external {@code uploads/} folder (movie posters and food images)
 * under the {@code /uploads/**} URL path and makes sure the folders exist.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @PostConstruct
    public void createUploadDirectories() throws IOException {
        Files.createDirectories(Paths.get(uploadDir, "movies"));
        Files.createDirectories(Paths.get(uploadDir, "food"));
    }

    @Override
    public void addResourceHandlers(@NonNull ResourceHandlerRegistry registry) {
        Path absolute = Paths.get(uploadDir).toAbsolutePath().normalize();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(absolute.toUri().toString());
    }
}
