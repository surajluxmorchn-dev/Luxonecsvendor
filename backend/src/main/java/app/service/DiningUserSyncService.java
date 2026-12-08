package app.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import app.dto.DiningDetailsRequest;

/**
 * Keeps customer-facing tables (event, restaurantdetails) in sync when dining vendors
 * create or update their dining profile, cuisines/facilities, menu, or photos.
 */
@Service
public class DiningUserSyncService {

    private static final Logger logger = LoggerFactory.getLogger(DiningUserSyncService.class);

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public DiningUserSyncService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public static String customerDiningId(String vendorId) {
        return "DIN_" + vendorId;
    }

    @PostConstruct
    public void syncAllOnStartup() {
        try {
            List<String> vendorIds = jdbcTemplate.queryForList(
                    "SELECT vendor_id FROM vendor_dining_details WHERE vendor_id IS NOT NULL AND vendor_id <> ''",
                    String.class
            );
            for (String vendorId : vendorIds) {
                syncDiningProfileFromRow(vendorId);
                syncDiningDetails(vendorId);
                syncDiningPhotosIfDiningVendor(vendorId);
                syncDiningOpeningHours(vendorId);
            }
        } catch (Exception ex) {
            logger.warn("Note during startup dining sync: {}", ex.getMessage());
        }
    }

    public void syncDiningProfile(String vendorId, DiningDetailsRequest req) {
        if (vendorId == null || vendorId.isBlank() || req == null) return;
        String location = joinNonBlank(req.restaurantAddress(), req.area(), req.city(), req.state(), req.pinCode());
        if (location.isBlank()) {
            location = "Chennai";
        }
        upsertCustomerDiningEvent(
                vendorId,
                req.restaurantName(),
                location,
                req.businessDescription(),
                req.tableBookingCharges(),
                req.latitude(),
                req.longitude()
        );
        try {
            jdbcTemplate.update(
                    "UPDATE event SET short_description = ? WHERE id = ?",
                    req.shortDescription(),
                    "DIN_" + vendorId
            );
        } catch (Exception ignored) {
            // short_description column is created by customer backend Hibernate ddl-auto=update
        }
        syncDiningCategoryLink(vendorId, req.restaurantType());
        syncDiningDetails(vendorId);
        syncDiningPhotosIfDiningVendor(vendorId);
        syncDiningOpeningHours(vendorId);
    }

    private void syncDiningCategoryLink(String vendorId, String restaurantType) {
        if (vendorId == null || vendorId.isBlank() || restaurantType == null || restaurantType.isBlank()) {
            return;
        }
        String trimmedType = restaurantType.trim();
        try {
            List<String> catIds = jdbcTemplate.queryForList(
                    "SELECT category_id FROM category WHERE parent_category = 'Dining' AND LOWER(category_name) = LOWER(?) LIMIT 1",
                    String.class,
                    trimmedType
            );
            String subcategoryId = catIds.isEmpty() ? null : catIds.get(0);
            jdbcTemplate.update(
                    "UPDATE event SET subcategory_id = COALESCE(?, subcategory_id), subcategory_name = ?, updated_at = NOW(), updated_by = ? WHERE id = ?",
                    subcategoryId, trimmedType, vendorId, customerDiningId(vendorId)
            );
        } catch (Exception ex) {
            logger.warn("Failed to sync dining category link for {}: {}", vendorId, ex.getMessage());
        }
    }

    public void syncDiningProfileFromRow(String vendorId) {
        if (vendorId == null || vendorId.isBlank()) return;
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT restaurant_name, restaurant_type, business_description, table_booking_charges, restaurant_address, area, city, state, pin_code, latitude, longitude FROM vendor_dining_details WHERE vendor_id = ? LIMIT 1",
                    vendorId
            );
            if (rows.isEmpty()) return;
            Map<String, Object> row = rows.get(0);
            String name = str(row.get("restaurant_name"));
            if (name.isBlank()) return;
            String location = joinNonBlank(
                    str(row.get("restaurant_address")),
                    str(row.get("area")),
                    str(row.get("city")),
                    str(row.get("state")),
                    str(row.get("pin_code"))
            );
            if (location.isBlank()) {
                location = "Chennai";
            }
            upsertCustomerDiningEvent(
                    vendorId,
                    name,
                    location,
                    str(row.get("business_description")),
                    row.get("table_booking_charges"),
                    row.get("latitude"),
                    row.get("longitude")
            );
            syncDiningCategoryLink(vendorId, str(row.get("restaurant_type")));
        } catch (Exception ex) {
            logger.warn("Failed to sync dining profile from row for {}: {}", vendorId, ex.getMessage());
        }
    }

    private void upsertCustomerDiningEvent(
            String vendorId,
            String restaurantName,
            String location,
            String description,
            Object tableBookingCharges,
            Object latitude,
            Object longitude) {
        String eventId = customerDiningId(vendorId);
        Object resolvedLat = latitude != null ? latitude : defaultLatForLocation(location);
        Object resolvedLng = longitude != null ? longitude : defaultLngForLocation(location);
        BigDecimal price = tableBookingCharges instanceof BigDecimal bd
                ? bd
                : (tableBookingCharges != null ? new BigDecimal(String.valueOf(tableBookingCharges)) : BigDecimal.ZERO);

        try {
            try {
                jdbcTemplate.update(
                        "DELETE FROM event WHERE vendor_id = ? AND LOWER(category_name) = 'dining' AND id <> ?",
                        vendorId, eventId
                );
            } catch (Exception ignored) {
                jdbcTemplate.update(
                        "UPDATE event SET event_status = 'INACTIVE' WHERE vendor_id = ? AND LOWER(category_name) = 'dining' AND id <> ?",
                        vendorId, eventId
                );
            }

            List<String> photoUrls = fetchDiningPhotoUrls(vendorId);
            String imagesJson = !photoUrls.isEmpty() ? objectMapper.writeValueAsString(photoUrls) : null;

            int updated = jdbcTemplate.update(
                    "UPDATE event SET event_name = ?, event_location = ?, event_description = ?, category_name = 'Dining', event_status = 'ACTIVE', latitude = COALESCE(?, latitude, ?), longitude = COALESCE(?, longitude, ?), event_price = ?, event_images = COALESCE(?, event_images), updated_at = NOW(), updated_by = ? WHERE id = ?",
                    restaurantName, location, description,
                    latitude, resolvedLat,
                    longitude, resolvedLng,
                    price, imagesJson, vendorId, eventId
            );
            if (updated == 0) {
                String initialImages = imagesJson != null ? imagesJson : "[]";
                jdbcTemplate.update(
                        "INSERT INTO event (id, vendor_id, event_name, event_location, event_description, category_name, event_status, latitude, longitude, event_price, event_images, created_at, created_by) VALUES (?, ?, ?, ?, ?, 'Dining', 'ACTIVE', ?, ?, ?, ?, NOW(), ?)",
                        eventId, vendorId, restaurantName, location, description,
                        resolvedLat, resolvedLng, price, initialImages, vendorId
                );
            }
        } catch (Exception ex) {
            logger.warn("Failed to upsert customer dining event for {}: {}", vendorId, ex.getMessage());
        }
    }

    public void syncDiningDetails(String vendorId) {
        if (vendorId == null || vendorId.isBlank()) return;
        String eventId = customerDiningId(vendorId);
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT cuisine, facilities, menu_images FROM restaurantdetails WHERE id = ? LIMIT 1",
                    vendorId
            );
            if (rows.isEmpty()) return;
            Map<String, Object> src = rows.get(0);
            Object cuisine = src.get("cuisine");
            Object facilities = src.get("facilities");
            String menuImages = normalizeMenuImagesJson(src.get("menu_images"));

            int updated = jdbcTemplate.update(
                    "UPDATE restaurantdetails SET cuisine = ?, facilities = ?, menu_images = ?, updated_at = NOW(), updated_by = ? WHERE id = ?",
                    cuisine, facilities, menuImages, vendorId, eventId
            );
            if (updated == 0) {
                String detailsId = "CSRD" + Math.abs((vendorId + System.currentTimeMillis()).hashCode());
                if (detailsId.length() > 30) {
                    detailsId = detailsId.substring(0, 30);
                }
                jdbcTemplate.update(
                        "INSERT INTO restaurantdetails (details_id, id, cuisine, facilities, menu_images, created_at, created_by, updated_at, updated_by) VALUES (?, ?, ?, ?, ?, NOW(), ?, NOW(), ?)",
                        detailsId, eventId, cuisine, facilities, menuImages, vendorId, vendorId
                );
            }
        } catch (Exception ex) {
            logger.warn("Failed to sync restaurantdetails for {}: {}", vendorId, ex.getMessage());
        }
    }

    public void syncDiningPhotosIfDiningVendor(String vendorId) {
        if (vendorId == null || vendorId.isBlank()) return;
        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM vendor_dining_details WHERE vendor_id = ?",
                    Integer.class,
                    vendorId
            );
            if (count == null || count == 0) return;

            List<String> photoUrls = fetchDiningPhotoUrls(vendorId);
            String eventId = customerDiningId(vendorId);
            String imagesJson = objectMapper.writeValueAsString(photoUrls);
            jdbcTemplate.update(
                    "UPDATE event SET event_images = ?, updated_at = NOW(), updated_by = ? WHERE id = ?",
                    imagesJson, vendorId, eventId
            );
        } catch (Exception ex) {
            logger.warn("Failed to sync dining photos for {}: {}", vendorId, ex.getMessage());
        }
    }

    public void syncDiningOpeningHours(String vendorId) {
        if (vendorId == null || vendorId.isBlank()) return;
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT day_of_week, slot_start_time, slot_end_time, status FROM time_slot WHERE vendor_id = ? ORDER BY FIELD(UPPER(day_of_week), 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')",
                    vendorId
            );
            if (rows.isEmpty()) return;

            String today = LocalDate.now(ZoneId.of("Asia/Kolkata")).getDayOfWeek().name();
            Map<String, Object> chosen = null;
            for (Map<String, Object> row : rows) {
                if (today.equalsIgnoreCase(str(row.get("day_of_week")))) {
                    chosen = row;
                    break;
                }
            }
            if (chosen == null) {
                for (Map<String, Object> row : rows) {
                    if (!"CLOSED".equalsIgnoreCase(str(row.get("status")))) {
                        chosen = row;
                        break;
                    }
                }
            }
            if (chosen == null) chosen = rows.get(0);

            String status = str(chosen.get("status"));
            String eventTime;
            if ("CLOSED".equalsIgnoreCase(status) || "INACTIVE".equalsIgnoreCase(status)) {
                eventTime = "Closed";
            } else {
                String start = formatTime12h(chosen.get("slot_start_time"));
                String end = formatTime12h(chosen.get("slot_end_time"));
                if (start.isBlank() || end.isBlank()) return;
                eventTime = start + " - " + end;
            }

            jdbcTemplate.update(
                    "UPDATE event SET event_time = ?, updated_at = NOW(), updated_by = ? WHERE id = ?",
                    eventTime, vendorId, customerDiningId(vendorId)
            );
        } catch (Exception ex) {
            logger.warn("Failed to sync dining opening hours for {}: {}", vendorId, ex.getMessage());
        }
    }

    private static String formatTime12h(Object raw) {
        if (raw == null) return "";
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) return "";
        try {
            LocalTime t = LocalTime.parse(s.length() > 5 ? s.substring(0, 8) : s);
            return t.format(DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH));
        } catch (Exception ignored) {
            return s;
        }
    }

    private List<String> fetchDiningPhotoUrls(String vendorId) {
        List<String> paths = jdbcTemplate.queryForList(
                "SELECT image_path FROM play_venue_photos WHERE vendor_id = ? AND (image_name IS NULL OR image_name NOT LIKE 'play-venue-%') ORDER BY uploaded_at DESC",
                String.class,
                vendorId
        );
        List<String> urls = new ArrayList<>();
        for (String path : paths) {
            String url = toPublicUploadUrl(path);
            if (!url.isBlank()) {
                urls.add(url);
            }
        }
        return urls;
    }

    private String normalizeMenuImagesJson(Object rawMenuImages) {
        if (rawMenuImages == null) return "[]";
        String raw = String.valueOf(rawMenuImages).trim();
        if (raw.isEmpty() || "null".equalsIgnoreCase(raw)) return "[]";
        try {
            List<String> paths = objectMapper.readValue(raw, new TypeReference<List<String>>() {});
            List<String> urls = new ArrayList<>();
            if (paths != null) {
                for (String path : paths) {
                    String url = toPublicUploadUrl(path);
                    if (!url.isBlank()) {
                        urls.add(url);
                    }
                }
            }
            return objectMapper.writeValueAsString(urls);
        } catch (Exception ex) {
            return raw;
        }
    }

    private static String toPublicUploadUrl(String path) {
        if (path == null || path.isBlank()) return "";
        String trimmed = path.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("data:")) {
            return trimmed;
        }
        if (trimmed.startsWith("/uploads/")) {
            return "http://localhost:8081" + trimmed;
        }
        if (trimmed.startsWith("uploads/")) {
            return "http://localhost:8081/" + trimmed;
        }
        String clean = trimmed.startsWith("/") ? trimmed.substring(1) : trimmed;
        return "http://localhost:8081/uploads/" + clean;
    }

    private static String str(Object obj) {
        return obj == null ? "" : String.valueOf(obj).trim();
    }

    private static String joinNonBlank(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                if (!sb.isEmpty()) sb.append(", ");
                sb.append(part.trim());
            }
        }
        return sb.toString();
    }

    private static double defaultLatForLocation(String location) {
        String loc = location == null ? "" : location.toLowerCase();
        if (loc.contains("bengaluru") || loc.contains("bangalore")) return 12.9716;
        if (loc.contains("mumbai")) return 19.0760;
        if (loc.contains("delhi")) return 28.6139;
        if (loc.contains("hyderabad")) return 17.3850;
        if (loc.contains("coimbatore")) return 11.0168;
        return 13.0827;
    }

    private static double defaultLngForLocation(String location) {
        String loc = location == null ? "" : location.toLowerCase();
        if (loc.contains("bengaluru") || loc.contains("bangalore")) return 77.5946;
        if (loc.contains("mumbai")) return 72.8777;
        if (loc.contains("delhi")) return 77.2090;
        if (loc.contains("hyderabad")) return 78.4867;
        if (loc.contains("coimbatore")) return 76.9558;
        return 80.2707;
    }
}
