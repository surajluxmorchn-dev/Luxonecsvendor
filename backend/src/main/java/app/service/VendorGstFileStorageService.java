

package app.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class VendorGstFileStorageService {

    private static final Set<String> ALLOWED_CONTENT_TYPES =
            Set.of("application/pdf", "image/jpeg", "image/png");

    private final Path uploadDirectory;

    public VendorGstFileStorageService(
            @Value("${cityspace.upload-dir:./private-uploads}") String uploadDir) {

        this.uploadDirectory = Paths.get(uploadDir)
                .toAbsolutePath()
                .normalize();
    }

    public String storeFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "GST certificate is required");
        }

        if (file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException(
                    "GST certificate must not exceed 5 MB");
        }

        String contentType = file.getContentType();

        if (contentType == null
                || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new IllegalArgumentException(
                    "GST certificate must be a PDF, JPG or PNG file");
        }

        try {
            Files.createDirectories(uploadDirectory);

            String originalName = file.getOriginalFilename();
            String extension = getSafeExtension(originalName, contentType);

            String fileName = "gst_certificate_"
                    + UUID.randomUUID() + extension;

            Path targetPath = uploadDirectory.resolve(fileName).normalize();

            if (!targetPath.startsWith(uploadDirectory)) {
                throw new IllegalArgumentException("Invalid file path");
            }

            Files.copy(file.getInputStream(), targetPath);

            return targetPath.toString();

        } catch (IOException exception) {
            throw new RuntimeException(
                    "Unable to store GST certificate", exception);
        }
    }

    private String getSafeExtension(
            String originalName, String contentType) {

        if (originalName != null) {
            String lowerName = originalName.toLowerCase();

            if (lowerName.endsWith(".pdf")
                    && "application/pdf".equals(contentType)) {
                return ".pdf";
            }

            if ((lowerName.endsWith(".jpg")
                    || lowerName.endsWith(".jpeg"))
                    && "image/jpeg".equals(contentType)) {
                return ".jpg";
            }

            if (lowerName.endsWith(".png")
                    && "image/png".equals(contentType)) {
                return ".png";
            }
        }

        throw new IllegalArgumentException(
                "File extension does not match its content type");
    }
}
