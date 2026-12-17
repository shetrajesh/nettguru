
package com.nettguru.springapp.document.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.YearMonth;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentStorageService {

    private final Path storageRoot;

    public DocumentStorageService(
            @Value("${app.document.storage-location}") String storageLocation) {

        this.storageRoot = Paths.get(storageLocation)
                .toAbsolutePath()
                .normalize();
    }

    public String storeFile(
            Long clientId,
            String reportingMonth,
            Long batchId,
            MultipartFile file) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Cannot store an empty file.");
        }

        if (clientId == null || batchId == null) {
            throw new IllegalArgumentException("Client ID and batch ID are required.");
        }

        YearMonth month = YearMonth.parse(reportingMonth);

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null || !originalFilename.contains(".")) {
            throw new IllegalArgumentException("File must have a valid extension.");
        }

        String extension = originalFilename.substring(
                originalFilename.lastIndexOf('.') + 1
        ).toLowerCase();

        if (!extension.matches("pdf|jpg|jpeg|png|csv|xls|xlsx")) {
            throw new IllegalArgumentException("Unsupported file extension.");
        }

        Path batchDirectory = storageRoot
                .resolve("clients")
                .resolve(String.valueOf(clientId))
                .resolve(String.valueOf(month.getYear()))
                .resolve(String.format("%02d", month.getMonthValue()))
                .resolve("batch-" + batchId)
                .normalize();

        if (!batchDirectory.startsWith(storageRoot)) {
            throw new SecurityException("Invalid storage path.");
        }

        Files.createDirectories(batchDirectory);

        String storedFilename = UUID.randomUUID() + "." + extension;

        Path destination = batchDirectory.resolve(storedFilename).normalize();

        if (!destination.startsWith(storageRoot)) {
            throw new SecurityException("Invalid file destination.");
        }

        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, destination);
        }

        return storageRoot.relativize(destination).toString();
    }

    // Load an existing file from private storage.
    public Resource loadFile(String relativeStoragePath) throws IOException {

        if (relativeStoragePath == null || relativeStoragePath.isBlank()) {
            throw new IllegalArgumentException("File storage path is missing.");
        }

        Path filePath = storageRoot
                .resolve(relativeStoragePath)
                .normalize();

        if (!filePath.startsWith(storageRoot)) {
            throw new SecurityException("Invalid file storage path.");
        }

        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new IOException("Document file not found.");
        }

        Resource resource = new UrlResource(filePath.toUri());

        if (!resource.exists() || !resource.isReadable()) {
            throw new IOException("Document file cannot be read.");
        }

        return resource;
    }
}
