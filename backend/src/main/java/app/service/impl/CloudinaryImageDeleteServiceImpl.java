
package app.service.impl;

import java.net.URI;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;

import app.service.CloudinaryImageDeleteService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CloudinaryImageDeleteServiceImpl
        implements CloudinaryImageDeleteService {

    private final Cloudinary cloudinary;

    @Override
    public void deleteFile(String secureUrl) {

        if (!StringUtils.hasText(secureUrl)) {
            throw new IllegalArgumentException(
                    "Cloudinary image URL is required");
        }

        try {
            URI uri = URI.create(secureUrl);

            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || !"res.cloudinary.com".equalsIgnoreCase(uri.getHost())) {
                throw new IllegalArgumentException(
                        "Invalid Cloudinary URL");
            }

            String path = uri.getPath();
            String uploadMarker = "/upload/";

            int uploadIndex = path.indexOf(uploadMarker);

            if (uploadIndex < 0) {
                throw new IllegalArgumentException(
                        "Invalid Cloudinary image URL");
            }

            String publicId = path.substring(
                    uploadIndex + uploadMarker.length());

            // Remove version number
            publicId = publicId.replaceFirst("^v\\d+/", "");

            // Remove file extension
            int extensionIndex = publicId.lastIndexOf(".");

            if (extensionIndex > 0) {
                publicId = publicId.substring(0, extensionIndex);
            }

            Map result = cloudinary.uploader().destroy(
                    publicId,
                    ObjectUtils.asMap(
                            "resource_type", "image",
                            "invalidate", true));

            String deleteStatus = (String) result.get("result");

            if (!"ok".equals(deleteStatus)) {
                throw new IllegalStateException(
                        "Cloudinary deletion failed: " + deleteStatus);
            }

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Failed to delete image from Cloudinary", e);
        }
    }
}
