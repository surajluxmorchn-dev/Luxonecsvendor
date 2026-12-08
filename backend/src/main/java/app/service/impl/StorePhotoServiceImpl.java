
package app.service.impl;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import app.dao.StorePhotoDAO;
import app.entity.StorePhoto;
import app.service.CloudinaryImageDeleteService;
import app.service.StorePhotoService;
import app.util.CloudinaryImageUtil;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class StorePhotoServiceImpl implements StorePhotoService {
release/New-Store-Dashboard
    private final StorePhotodao storePhotoDAO;
    private final CloudinaryImageUtil cloudinaryImageUtil;
    private final CloudinaryImageDeleteService cloudinaryImageDeleteService;

    private final StorePhotoDAO storePhotoDAO;
DVLP

    @Override
    public List<StorePhoto> createPhotos(
            String vendorId,
            String photoType,
            Integer displayOrder,
            String status,
            MultipartFile[] files) {

        if (vendorId == null || vendorId.isBlank()) {
            throw new IllegalArgumentException("Vendor ID is required");
        }

        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("Please select at least one image");
        }

        String folderName =
                "uploads/stores/" + vendorId + "/store-photos";

        // Existing Cloudinary upload method - unchanged
        List<String> imageUrls =
                cloudinaryImageUtil.storeFiles(folderName, files);

        List<StorePhoto> savedPhotos = new ArrayList<>();

        try {

            for (int i = 0; i < imageUrls.size(); i++) {

                MultipartFile file = files[i];

                StorePhoto photo = new StorePhoto();

                photo.setPhotoId(UUID.randomUUID().toString());
                photo.setVendorId(vendorId);
                photo.setPhotoUrl(imageUrls.get(i));
                photo.setPhotoType(photoType);

                photo.setDisplayOrder(
                        displayOrder == null ? i + 1 : displayOrder + i);

                photo.setStatus(
                        status == null || status.isBlank()
                                ? "ACTIVE"
                                : status);

                // Cloudinary image metadata
                String originalFilename = file.getOriginalFilename();

                photo.setOriginalFilename(originalFilename);
                photo.setFileSizeBytes(file.getSize());

                // Extract image format
                if (originalFilename != null
                        && originalFilename.contains(".")) {

                    String extension = originalFilename.substring(
                            originalFilename.lastIndexOf(".") + 1);

                    photo.setFileFormat(
                            extension.toLowerCase(Locale.ROOT));
                }

                // Extract Cloudinary public ID from URL
                photo.setPublicId(
                        extractPublicId(imageUrls.get(i)));

                // Read image dimensions
                setImageDimensions(photo, file);

                // Save database record
                int inserted = storePhotoDAO.save(photo);

                if (inserted <= 0) {
                    throw new IllegalStateException(
                            "Failed to save photo details in database");
                }

                StorePhoto saved =
                        storePhotoDAO.findByPhotoId(photo.getPhotoId());

                if (saved == null) {
                    throw new IllegalStateException(
                            "Saved photo could not be retrieved");
                }

                savedPhotos.add(saved);
            }

            return savedPhotos;

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Photo upload completed but database save failed", e);
        }
    }

    private String extractPublicId(String secureUrl) {

        try {
            String path = java.net.URI.create(secureUrl).getPath();

            int uploadIndex = path.indexOf("/upload/");

            if (uploadIndex < 0) {
                return null;
            }

            String publicId = path.substring(uploadIndex + 8);

            // Remove Cloudinary version number
            publicId = publicId.replaceFirst("^v\\d+/", "");

            // Remove image extension
            int extensionIndex = publicId.lastIndexOf(".");

            if (extensionIndex > 0) {
                publicId = publicId.substring(0, extensionIndex);
            }

            return publicId;

        } catch (Exception e) {
            return null;
        }
    }

    private void setImageDimensions(
            StorePhoto photo,
            MultipartFile file) {

        try {

            BufferedImage image = ImageIO.read(file.getInputStream());

            if (image != null) {
                photo.setImageWidth(image.getWidth());
                photo.setImageHeight(image.getHeight());
            }

        } catch (IOException e) {

            throw new IllegalStateException(
                    "Unable to read image dimensions", e);
        }
    }

    @Override
    public List<StorePhoto> getAllPhotos() {
        return storePhotoDAO.findAll();
    }

    @Override
    public StorePhoto getPhotoById(String photoId) {
        return storePhotoDAO.findByPhotoId(photoId);
    }

    @Override
    public List<StorePhoto> getPhotosByVendorId(String vendorId) {
        return storePhotoDAO.findByVendorId(vendorId);
    }

    @Override
    public StorePhoto updatePhoto(String photoId, StorePhoto photo) {

        photo.setPhotoId(photoId);

        int updated = storePhotoDAO.update(photo);

        return updated > 0
                ? storePhotoDAO.findByPhotoId(photoId)
                : null;
    }

    @Override
    public void deletePhoto(String photoId) {

        StorePhoto photo = storePhotoDAO.findByPhotoId(photoId);

        if (photo == null) {
            return;
        }

        // Delete from Cloudinary
        cloudinaryImageDeleteService.deleteFile(photo.getPhotoUrl());

        // Delete from MySQL
        int deleted = storePhotoDAO.deleteByPhotoId(photoId);

        if (deleted <= 0) {
            throw new IllegalStateException(
                    "Cloudinary image deleted, but database record deletion failed");
        }
    }
}
