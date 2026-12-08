package app.service.impl;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import app.dao.EventDao;
import app.dao.EventPhotoDao;
import app.dao.EventSettingsDao;
import app.dto.EventPhotoDto;
import app.entity.EventPhoto;
import app.service.EventPhotoService;
import app.util.CloudinaryImageUtil;

import lombok.RequiredArgsConstructor;

import static app.util.EventServiceSupport.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventPhotoServiceImpl implements EventPhotoService {

    private final EventPhotoDao dao;

    private final EventDao events;

    private final EventSettingsDao settings;

    private final CloudinaryImageUtil uploads;

    private static final String IMAGE_TYPE = "gallery";

    // GET ALL EVENT PHOTOS

    @Override
    public List<EventPhotoDto> list(
            String vendorId,
            String eventId) {

        vendor(settings, vendorId, false);

        return dao.findAll(vendorId, eventId)
                .stream()
                .map(photo -> copy(
                        photo,
                        new EventPhotoDto()))
                .toList();
    }

    // UPLOAD MULTIPLE PHOTOS TO CLOUDINARY

    @Override
    @Transactional
    public void save(
            String vendorId,
            String eventId,
            List<MultipartFile> files) {

        vendor(settings, vendorId, true);

        lock(events, vendorId, eventId);

        validateFiles(files);

        // Upload multiple images to Cloudinary

        List<String> imageUrls = uploadPhotos(
                vendorId,
                eventId,
                files);

        // Save each image URL in MySQL

        for (int i = 0; i < imageUrls.size(); i++) {

            EventPhoto photo = new EventPhoto();

            photo.setEventId(eventId);

            setPhotoDetails(
                    photo,
                    imageUrls.get(i),
                    files.get(i));

            changed(dao.add(vendorId, photo));
        }
    }

    // UPDATE EXISTING PHOTO

    @Override
    @Transactional
    public void update(
            String vendorId,
            String eventId,
            Long recordId,
            MultipartFile file) {

        vendor(settings, vendorId, true);

        lock(events, vendorId, eventId);

        require(
                recordId != null && recordId > 0,
                "Invalid recordId");

        // Find existing photo

        EventPhoto photo = found(
                dao.findById(
                        vendorId,
                        eventId,
                        recordId));

        require(
                file != null && !file.isEmpty(),
                "Replacement image is required");

        // Upload replacement image to Cloudinary

        List<String> imageUrls = uploadPhotos(
                vendorId,
                eventId,
                List.of(file));

        String newImageUrl = imageUrls.get(0);

        // Update photo details

        setPhotoDetails(
                photo,
                newImageUrl,
                file);

        // Update Cloudinary URL in MySQL

        changed(dao.update(vendorId, photo));
    }

    // DELETE EVENT PHOTO

    @Override
    @Transactional
    public void delete(
            String vendorId,
            String eventId,
            Long recordId) {

        vendor(settings, vendorId, true);

        lock(events, vendorId, eventId);

        require(
                recordId != null && recordId > 0,
                "Invalid recordId");

        // Validate existing photo

        found(dao.findById(
                vendorId,
                eventId,
                recordId));

        // Delete photo record from MySQL

        changed(dao.delete(
                vendorId,
                eventId,
                recordId));
    }

    // CREATE OR UPDATE PHOTO

    @Override
    @Transactional
    public void save(
            String vendorId,
            String eventId,
            Long recordId,
            List<MultipartFile> files) {

        validateFiles(files);

        // Create new photos

        if (recordId == null) {

            save(
                    vendorId,
                    eventId,
                    files);

        } else {

            // Update existing photo

            require(
                    recordId > 0,
                    "Invalid recordId");

            require(
                    files.size() == 1,
                    "Only one replacement image allowed");

            update(
                    vendorId,
                    eventId,
                    recordId,
                    files.get(0));
        }
    }

    // UPLOAD PHOTOS USING CLOUDINARY IMAGE UTIL

    private List<String> uploadPhotos(
            String vendorId,
            String eventId,
            List<MultipartFile> files) {

        validateFiles(files);

        // Validate vendor ID

        require(
                vendorId != null
                        && vendorId.matches("[a-zA-Z0-9_-]+"),
                "Invalid vendorId");

        // Validate event ID

        require(
                eventId != null
                        && eventId.matches("[a-zA-Z0-9_-]+"),
                "Invalid eventId");

        // Generate Cloudinary folder name

        String folderName = "vendors/"
                + vendorId
                + "/events/"
                + eventId
                + "/"
                + IMAGE_TYPE;

        // Convert List to MultipartFile array

        MultipartFile[] imageFiles =
                files.toArray(new MultipartFile[0]);

        // Upload images using existing CloudinaryImageUtil

        List<String> imageUrls = uploads.storeFiles(
                folderName,
                imageFiles);

        // Validate returned image URLs

        require(
                imageUrls != null
                        && imageUrls.size() == files.size(),
                "Cloudinary image upload failed");

        return imageUrls;
    }

    // VALIDATE UPLOAD FILES

    private void validateFiles(
            List<MultipartFile> files) {

        require(
                files != null && !files.isEmpty(),
                "Files required");

        require(
                files.stream().allMatch(
                        file -> file != null
                                && !file.isEmpty()),
                "Empty file is not allowed");
    }

    // SET PHOTO DETAILS

    private void setPhotoDetails(
            EventPhoto photo,
            String imageUrl,
            MultipartFile file) {

        String photoName = imageUrl.substring(
                imageUrl.lastIndexOf('/') + 1);

        photo.setPhotoPath(imageUrl);

        photo.setPhotoName(photoName);

        photo.setFileSize(file.getSize());

        photo.setFileType(getFileType(photoName));
    }

    // GET IMAGE FILE TYPE

    private String getFileType(String fileName) {

        String name = fileName.toLowerCase(Locale.ROOT);

        if (name.endsWith(".png")) {

            return "image/png";

        } else if (name.endsWith(".webp")) {

            return "image/webp";

        } else if (name.endsWith(".jpg")
                || name.endsWith(".jpeg")) {

            return "image/jpeg";
        }

        return "application/octet-stream";
    }
}