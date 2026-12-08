release/New-Store-Dashboard

DVLP
package app.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;

@Component
public class CloudinaryImageUtil {

    private static final long MAX_FILE_SIZE = 2 * 1024 * 1024;

    private static final List<String> ALLOWED_EXTENSIONS =
            List.of("png", "jpg", "jpeg", "webp");

    private final Cloudinary cloudinary;

    public CloudinaryImageUtil(Cloudinary cloudinary) {
        this.cloudinary = cloudinary;
    }

    public List<String> storeFiles(String folderName, MultipartFile[] files) {

        validateFolder(folderName);

        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("Please select at least one image");
        }

        // Validate every file before uploading anything.
        for (MultipartFile file : files) {
            validateFile(file);
        }

        List<String> imageUrls = new ArrayList<>();
        List<String> uploadedPublicIds = new ArrayList<>();

        try {

            for (MultipartFile file : files) {

                String publicId = UUID.randomUUID().toString();

                Map uploadResult = cloudinary.uploader().upload(
                        file.getBytes(),
                        ObjectUtils.asMap(
                                "folder", folderName,
                                "public_id", publicId,
                                "resource_type", "image",
                                "overwrite", false
                        )
                );

                String secureUrl = (String) uploadResult.get("secure_url");
                String uploadedId = (String) uploadResult.get("public_id");

                if (!StringUtils.hasText(secureUrl)) {
                    throw new IllegalStateException(
                            "Cloudinary did not return an image URL");
                }

                imageUrls.add(secureUrl);

                if (StringUtils.hasText(uploadedId)) {
                    uploadedPublicIds.add(uploadedId);
                }
            }

            return imageUrls;

        } catch (Exception e) {

            // Clean up images uploaded before a later upload failed.
            for (String publicId : uploadedPublicIds) {
                try {
                    cloudinary.uploader().destroy(
                            publicId,
                            ObjectUtils.asMap("resource_type", "image")
                    );
                } catch (Exception cleanupException) {
                    // Preserve the original upload failure.
                }
            }

            throw new IllegalStateException(
                    "Failed to upload images to Cloudinary", e);
        }
    }

    private void validateFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Image file cannot be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Each image must be 2 MB or smaller");
        }

        String originalFilename = StringUtils.cleanPath(
                file.getOriginalFilename() == null
                        ? ""
                        : file.getOriginalFilename()
        );

        if (!StringUtils.hasText(originalFilename)
                || originalFilename.contains("..")) {
            throw new IllegalArgumentException("Invalid image filename");
        }

        String extension = StringUtils.getFilenameExtension(originalFilename);

        if (!StringUtils.hasText(extension)
                || !ALLOWED_EXTENSIONS.contains(
                        extension.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException(
                    "Only PNG, JPG, JPEG and WEBP images are allowed");
        }
    }

    private void validateFolder(String folderName) {

        if (!StringUtils.hasText(folderName)) {
            throw new IllegalArgumentException(
                    "Cloudinary folder name cannot be empty");
        }

        String normalizedFolder = folderName.replace("\\", "/");

        for (String segment : normalizedFolder.split("/")) {
            if ("..".equals(segment)) {
                throw new IllegalArgumentException(
                        "Invalid Cloudinary folder name");
            }
        }
    }
 release/New-Store-Dashboard
}

}
 DVLP
