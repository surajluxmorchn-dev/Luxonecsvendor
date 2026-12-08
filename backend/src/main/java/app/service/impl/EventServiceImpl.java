package app.service.impl;

import java.util.List;
import java.util.Objects;

import org.springframework.beans.BeanUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import app.dao.EventDao;
import app.dao.EventSettingsDao;
import app.dto.EventDto;
import app.entity.Event;
import app.service.EventService;
import app.util.CloudinaryImageUtil;

import lombok.RequiredArgsConstructor;

import static app.util.EventServiceSupport.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventServiceImpl implements EventService {

    private final EventDao dao;

    private final EventSettingsDao settings;

    private final CloudinaryImageUtil uploads;

    private static final String IMAGE_TYPE = "banner";

    // GET ALL EVENTS

    @Override
    public List<EventDto> list(
            String vendorId,
            String eventId) {

        vendor(settings, vendorId, false);

        return dao.findAll(vendorId, eventId)
                .stream()
                .map(event -> {

                    EventDto dto = copy(
                            event,
                            new EventDto());

                    dto.setEventId(event.getId());

                    return dto;
                })
                .toList();
    }

    // CREATE EVENT

    @Override
    @Transactional
    public String add(
            String vendorId,
            EventDto dto,
            List<MultipartFile> files) {

        require(dto != null, "Request is required");

        vendor(settings, vendorId, true);

        Event event = copy(dto, new Event());

        event.setId(dao.nextEventId());

        event.setVendorId(vendorId);

        // Artist image must be uploaded through Artist API

        event.setArtistImage(null);

        validateEvent(event);

        // Upload banner images to Cloudinary

        List<String> imageUrls = uploadBannerImages(
                vendorId,
                event.getId(),
                files);

        // Set Cloudinary secure image URLs

        event.setEventImages(imageUrls);

        // Save event details in MySQL

        changed(dao.add(vendorId, event));

        return event.getId();
    }

    // UPDATE EVENT

    @Override
    @Transactional
    public String update(
            String vendorId,
            String eventId,
            EventDto dto,
            List<MultipartFile> files) {

        require(dto != null, "Request is required");

        text(eventId, "eventId");

        vendor(settings, vendorId, true);

        // Validate and lock existing event

        Event event = lock(
                dao,
                vendorId,
                eventId);

        // Update only allowed properties

        BeanUtils.copyProperties(
                dto,
                event,
                "id",
                "eventId",
                "vendorId",
                "userId",
                "eventImages",
                "createdAt",
                "createdBy",
                "updatedAt",
                "updatedBy",
                "rating",
                "mostVisited",
                "artistImage",
                "artistName",
                "artistBio",
                "artistHighlights",
                "vipMultiplier",
                "premiumMultiplier"
        );

        validateEvent(event);

        // Upload new banner images if provided

        if (files != null && !files.isEmpty()) {

            List<String> newImages = uploadBannerImages(
                    vendorId,
                    eventId,
                    files);

            // Replace existing image URLs

            event.setEventImages(newImages);
        }

        // Retain existing images if no files are provided

        // Update event details in MySQL

        changed(dao.update(vendorId, event));

        return eventId;
    }

    // DELETE EVENT

    @Override
    @Transactional
    public void delete(
            String vendorId,
            String eventId) {

        text(eventId, "eventId");

        vendor(settings, vendorId, true);

        // Validate and lock existing event

        found(dao.lockEventForDelete(
                vendorId,
                eventId));

        // Prevent deletion if booking history exists

        if (dao.countEventBookings(
                vendorId,
                eventId) > 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Event cannot be permanently deleted "
                            + "because booking history exists");
        }

        // Delete associated event records

        dao.deleteEventChildren(
                vendorId,
                eventId);

        // Delete event from MySQL

        if (dao.delete(vendorId, eventId) != 1) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Event deletion failed");
        }
    }

    // CREATE OR UPDATE EVENT

    @Override
    @Transactional
    public String save(
            String vendorId,
            String eventId,
            EventDto dto,
            List<MultipartFile> files) {

        require(dto != null, "Request is required");

        require(
                dto.getEventId() == null
                        || Objects.equals(
                                dto.getEventId(),
                                eventId),

                "Body ID must match the query parameter; "
                        + "omit both IDs for create");

        // Create new event

        if (eventId == null) {

            return add(
                    vendorId,
                    dto,
                    files);
        }

        // Update existing event

        require(
                !eventId.isBlank(),
                "Invalid eventId");

        return update(
                vendorId,
                eventId,
                dto,
                files);
    }

    // UPLOAD BANNER IMAGES TO CLOUDINARY

    private List<String> uploadBannerImages(
            String vendorId,
            String eventId,
            List<MultipartFile> files) {

        // Banner image upload is optional

        if (files == null || files.isEmpty()) {

            return List.of();
        }

        // Validate upload files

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

        // Upload images using CloudinaryImageUtil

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

    // VALIDATE EVENT DETAILS

    private void validateEvent(Event event) {

        text(
                event.getEventName(),
                "eventName");

        text(
                event.getCategoryName(),
                "categoryName");

        require(
                event.getDurationMinutes() != null
                        && event.getDurationMinutes() > 0,
                "Duration must be positive");

        require(
                event.getAgeLimit() == null
                        || event.getAgeLimit() >= 0,
                "Invalid age limit");

        date(event.getEventDate());

        time(event.getEventTime());

        price(event.getEventPrice());

        event.setEventStatus(
                status(event.getEventStatus()));
    }
}