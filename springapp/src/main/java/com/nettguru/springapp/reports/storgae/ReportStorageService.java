
package com.nettguru.springapp.reports.storgae;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.YearMonth;
import java.util.UUID;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ReportStorageService {

    private static final long MAX_FILE_SIZE =
            15L * 1024 * 1024;

    private final Path storageRoot;

    public ReportStorageService(
            @Value("${app.report.storage-location}") String storageLocation) {

        this.storageRoot = Paths.get(storageLocation)
                .toAbsolutePath()
                .normalize();
    }

    public int getPageCount(MultipartFile file)
            throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Cannot process an empty report."
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Report PDF cannot exceed 15 MB."
            );
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null
                || !originalFilename.toLowerCase().endsWith(".pdf")) {
            throw new IllegalArgumentException(
                    "Only PDF reports are supported."
            );
        }

        try (PDDocument document = Loader.loadPDF(file.getBytes())) {

            int pageCount = document.getNumberOfPages();

            if (pageCount <= 0) {
                throw new IllegalArgumentException(
                        "The PDF must contain at least one page."
                );
            }

            return pageCount;

        } catch (IOException exception) {
            throw new IllegalArgumentException(
                    "The uploaded file is not a valid readable PDF.",
                    exception
            );
        }
    }

    public String storeFile(
            Long clientId,
            String reportingMonth,
            MultipartFile file) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Cannot store an empty report."
            );
        }

        if (clientId == null || clientId <= 0) {
            throw new IllegalArgumentException(
                    "Valid client ID is required."
            );
        }

        // Validate the PDF before storing it.
        getPageCount(file);

        YearMonth month;

        try {
            month = YearMonth.parse(reportingMonth);
        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "Reporting month must use YYYY-MM format."
            );
        }

        Path reportDirectory = storageRoot
                .resolve("clients")
                .resolve(String.valueOf(clientId))
                .resolve(String.valueOf(month.getYear()))
                .resolve(String.format("%02d", month.getMonthValue()))
                .normalize();

        if (!reportDirectory.startsWith(storageRoot)) {
            throw new SecurityException(
                    "Invalid report storage path."
            );
        }

        Files.createDirectories(reportDirectory);

        String storedFilename = UUID.randomUUID() + ".pdf";

        Path destination = reportDirectory
                .resolve(storedFilename)
                .normalize();

        if (!destination.startsWith(storageRoot)) {
            throw new SecurityException(
                    "Invalid report destination."
            );
        }

        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, destination);
        }

        return storageRoot.relativize(destination).toString();
    }

    public Resource loadFile(String relativeStoragePath)
            throws IOException {

        if (relativeStoragePath == null
                || relativeStoragePath.isBlank()) {
            throw new IllegalArgumentException(
                    "Report storage path is missing."
            );
        }

        Path filePath = storageRoot
                .resolve(relativeStoragePath)
                .normalize();

        if (!filePath.startsWith(storageRoot)) {
            throw new SecurityException(
                    "Invalid report storage path."
            );
        }

        if (!Files.exists(filePath)
                || !Files.isRegularFile(filePath)) {
            throw new IOException(
                    "Report file not found."
            );
        }

        Resource resource = new UrlResource(filePath.toUri());

        if (!resource.exists() || !resource.isReadable()) {
            throw new IOException(
                    "Report file cannot be read."
            );
        }

        return resource;
    }
}
