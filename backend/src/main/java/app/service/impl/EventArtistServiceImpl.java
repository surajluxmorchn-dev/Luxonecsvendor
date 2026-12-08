package app.service.impl;

import static app.util.EventServiceSupport.changed;
import static app.util.EventServiceSupport.copy;
import static app.util.EventServiceSupport.found;
import static app.util.EventServiceSupport.lock;
import static app.util.EventServiceSupport.require;
import static app.util.EventServiceSupport.text;
import static app.util.EventServiceSupport.vendor;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import app.dao.EventArtistDao;
import app.dao.EventDao;
import app.dao.EventSettingsDao;
import app.dto.EventArtistDto;
import app.entity.EventArtist;
import app.service.EventArtistService;
import app.util.CloudinaryImageUtil;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventArtistServiceImpl implements EventArtistService {

    private final EventArtistDao dao;

    private final EventDao events;

    private final EventSettingsDao settings;

    private final CloudinaryImageUtil uploads;

    private static final String IMAGE_TYPE = "artists";

    // GET ALL ARTISTS

    @Override
    public List<EventArtistDto> list(
            String vendorId,
            String eventId) {

        vendor(settings, vendorId, false);

        return dao.findAll(vendorId, eventId)
                .stream()
                .map(artist -> copy(
                        artist,
                        new EventArtistDto()))
                .toList();
    }

    // CREATE ARTIST

    @Override
    @Transactional
    public void add(
            String vendorId,
            String eventId,
            EventArtistDto dto,
            List<MultipartFile> files) {

        vendor(settings, vendorId, true);

        lock(events, vendorId, eventId);

        require(dto != null, "Request is required");

        EventArtist artist = copy(dto, new EventArtist());

        artist.setEventId(eventId);

        artist.setId(null);

        text(artist.getArtistName(), "artistName");

        validateFiles(files);

        // Upload image to Cloudinary

        String imageUrl = uploadArtistImage(
                vendorId,
                eventId,
                files);

        // Set Cloudinary image URL

        artist.setArtistImage(imageUrl);

        // Save artist details in MySQL

        changed(dao.add(vendorId, artist));

        events.syncPrimaryArtist(vendorId, eventId);
    }

    // UPDATE ARTIST

    @Override
    @Transactional
    public void update(
            String vendorId,
            String eventId,
            Long recordId,
            EventArtistDto dto,
            List<MultipartFile> files) {

        vendor(settings, vendorId, true);

        lock(events, vendorId, eventId);

        require(
                recordId != null && recordId > 0,
                "Invalid recordId");

        require(dto != null, "Request is required");

        // Find existing artist

        EventArtist oldArtist = found(
                dao.findById(
                        vendorId,
                        eventId,
                        recordId));

        EventArtist artist = copy(dto, new EventArtist());

        artist.setEventId(eventId);

        artist.setId(recordId);

        text(artist.getArtistName(), "artistName");

        validateFiles(files);

        // Upload new image if available

        String imageUrl = uploadArtistImage(
                vendorId,
                eventId,
                files);

        // Retain old image if no new image is uploaded

        artist.setArtistImage(
                imageUrl != null
                        ? imageUrl
                        : oldArtist.getArtistImage());

        // Update artist details in MySQL

        changed(dao.update(vendorId, artist));

        events.syncPrimaryArtist(vendorId, eventId);
    }

    // DELETE ARTIST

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

        // Validate artist record

        found(dao.findById(
                vendorId,
                eventId,
                recordId));

        // Delete artist from MySQL

        changed(dao.delete(
                vendorId,
                eventId,
                recordId));

        events.syncPrimaryArtist(vendorId, eventId);
    }

    // CREATE OR UPDATE ARTIST

    @Override
    @Transactional
    public void save(
            String vendorId,
            String eventId,
            Long recordId,
            EventArtistDto dto,
            List<MultipartFile> files) {

        require(dto != null, "Request is required");

        require(
                dto.getId() == null
                        || Objects.equals(
                                dto.getId(),
                                recordId),
                "Body ID must match the query parameter; "
                        + "omit both IDs for create");

        if (recordId == null) {

            add(
                    vendorId,
                    eventId,
                    dto,
                    files);

        } else {

            require(
                    recordId > 0,
                    "Invalid recordId");

            update(
                    vendorId,
                    eventId,
                    recordId,
                    dto,
                    files);
        }
    }

    // UPLOAD ARTIST IMAGE TO CLOUDINARY

    private String uploadArtistImage(
            String vendorId,
            String eventId,
            List<MultipartFile> files) {

        // Image upload is optional

        if (files == null || files.isEmpty()) {

            return null;
        }

        // Validate folder identifiers

        require(
                vendorId != null
                        && vendorId.matches("[a-zA-Z0-9_-]+"),
                "Invalid vendorId");

        require(
                eventId != null
                        && eventId.matches("[a-zA-Z0-9_-]+"),
                "Invalid eventId");

        // Create Cloudinary folder name

        String folderName = "vendors/"
                + vendorId
                + "/events/"
                + eventId
                + "/"
                + IMAGE_TYPE;

        // Convert List to MultipartFile array

        MultipartFile[] imageFiles =
                files.toArray(new MultipartFile[0]);

        // Upload using existing CloudinaryImageUtil

        List<String> imageUrls = uploads.storeFiles(
                folderName,
                imageFiles);

        // Return uploaded image URL

        return imageUrls.isEmpty()
                ? null
                : imageUrls.get(0);
    }

    // VALIDATE ARTIST IMAGE

    private void validateFiles(
            List<MultipartFile> files) {

        require(
                files == null || files.size() <= 1,
                "Only one artist photo allowed");

        if (files != null && !files.isEmpty()) {

            MultipartFile file = files.get(0);

            require(
                    file != null && !file.isEmpty(),
                    "Empty image is not allowed");
        }
    }
}