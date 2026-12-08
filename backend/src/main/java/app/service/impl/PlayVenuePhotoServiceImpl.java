
package app.service.impl;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import app.dao.PlayVenuePhotoDao;
import app.dto.PlayVenuePhotoResponse;
import app.service.DiningUserSyncService;
import app.service.PlayVenuePhotoService;
import app.util.FileStorageUtil;

@Service
public class PlayVenuePhotoServiceImpl
        implements PlayVenuePhotoService {

    private static final long MAX_FILE_SIZE = 2 * 1024 * 1024;

    private static final Set<String> ALLOWED_EXTENSIONS =
            Set.of("png", "jpg", "jpeg", "webp");

    private final PlayVenuePhotoDao dao;
    private final FileStorageUtil fileStorageUtil;
    private final DiningUserSyncService diningUserSyncService;

    public PlayVenuePhotoServiceImpl(
            PlayVenuePhotoDao dao,
            FileStorageUtil fileStorageUtil,
            DiningUserSyncService diningUserSyncService) {
        this.dao = dao;
        this.fileStorageUtil = fileStorageUtil;
        this.diningUserSyncService = diningUserSyncService;
    }

    @Override
    @Transactional
    public String uploadPhotos(
            String vendorId,
            MultipartFile[] files) {

        validateVendorId(vendorId);

        if (files == null || files.length == 0) {
            throw new IllegalArgumentException(
                    "Select at least one image");
        }

        for (MultipartFile file : files) {

            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException(
                        "Uploaded image cannot be empty");
            }

            if (file.getSize() > MAX_FILE_SIZE) {
                throw new IllegalArgumentException(
                        "Each image must be less than or equal to 2 MB");
            }

            String originalName = StringUtils.cleanPath(
                    file.getOriginalFilename() == null
                            ? ""
                            : file.getOriginalFilename());

            if (originalName.isBlank()
                    || originalName.contains("..")) {
                throw new IllegalArgumentException(
                        "Invalid image filename");
            }

            String extension = getExtension(originalName);

            if (!ALLOWED_EXTENSIONS.contains(extension)) {
                throw new IllegalArgumentException(
                        "Only PNG, JPG, JPEG and WEBP files are allowed");
            }

            List<String> storedPaths = fileStorageUtil.storeFiles(
                    "play-venue/" + vendorId,
                    new MultipartFile[] { file });
            String databasePath = storedPaths.get(0);

            int saved = dao.savePhoto(
                    vendorId,
                    originalName,
                    databasePath);

            if (saved == 0) {
                fileStorageUtil.deleteFile(databasePath);
                throw new IllegalStateException(
                        "Unable to save photo details");
            }
        }

        diningUserSyncService.syncDiningPhotosIfDiningVendor(vendorId);

        return "Venue photos uploaded successfully";
    }

    @Override
    public List<PlayVenuePhotoResponse> getPhotos(String vendorId) {

        validateVendorId(vendorId);

        return dao.getPhotos(vendorId);
    }

    @Override
    @Transactional
    public String deletePhoto(Long photoId, String vendorId) {

        validateVendorId(vendorId);

        if (photoId == null || photoId <= 0) {
            throw new IllegalArgumentException("Invalid Photo ID");
        }

        List<PlayVenuePhotoResponse> photos =
                dao.getPhotos(vendorId);

        PlayVenuePhotoResponse photo = photos.stream()
                .filter(item -> photoId.equals(item.getPhotoId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Photo not found"));

        int deleted = dao.deletePhoto(photoId, vendorId);

        if (deleted == 0) {
            throw new IllegalArgumentException(
                    "Unable to delete photo");
        }

        String relativePath = photo.getImagePath().startsWith("play-venue/")
                ? photo.getImagePath()
                : "play-venue/" + photo.getImagePath();
        fileStorageUtil.deleteFile(relativePath);
        diningUserSyncService.syncDiningPhotosIfDiningVendor(vendorId);

        return "Venue photo deleted successfully";
    }

    private void validateVendorId(String vendorId) {

        if (vendorId == null || vendorId.isBlank()) {
            throw new IllegalArgumentException(
                    "Vendor ID is required");
        }

        if (!vendorId.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException(
                    "Invalid Vendor ID");
        }
    }

    private String getExtension(String fileName) {

        int index = fileName.lastIndexOf('.');

        if (index < 0 || index == fileName.length() - 1) {
            throw new IllegalArgumentException(
                    "Image file extension is required");
        }

        return fileName.substring(index + 1).toLowerCase();
    }
}
