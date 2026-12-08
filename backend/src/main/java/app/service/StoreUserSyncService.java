package app.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;

import app.dto.StoreDetailsRequest;
import app.entity.Offers;
import app.entity.Product;
import app.entity.ProductCategory;
import app.entity.StoreRegistration;

/**
 * Keeps the customer-facing tables (event, store_details, store_product, store_category, offer)
 * in sync when vendors create or update store data in the vendor dashboard.
 */
@Service
public class StoreUserSyncService {

    private static final Logger logger = LoggerFactory.getLogger(StoreUserSyncService.class);

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public StoreUserSyncService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public static String customerStoreId(String vendorId) {
        return "STORE_" + vendorId;
    }

    public void syncStore(StoreRegistration store) {
        if (store == null || store.getVendorId() == null || store.getVendorId().isBlank()) return;
        String location = joinNonBlank(store.getStreetAddress(), store.getArea(), store.getCity(), store.getState(), store.getPostalCode());
        upsertCustomerStore(
                store.getVendorId(),
                store.getStoreName(),
                store.getBusinessType(),
                store.getStoreDescription(),
                store.getStoreCategory(),
                location,
                store.getLatitude(),
                store.getLongitude(),
                store.getStoreLogo()
        );
    }

    public void syncStoreDetails(String vendorId, StoreDetailsRequest req) {
        if (vendorId == null || vendorId.isBlank() || req == null) return;
        String location = joinNonBlank(req.streetAddress(), req.area(), req.city(), req.state(), req.postalCode());
        upsertCustomerStore(
                vendorId,
                req.storeName(),
                req.businessType(),
                req.storeDescription(),
                req.storeCategory(),
                location,
                req.latitude(),
                req.longitude(),
                req.storeLogo()
        );
    }

    private void upsertCustomerStore(
            String vendorId,
            String storeName,
            String shortDescription,
            String storeDescription,
            String storeCategory,
            String location,
            Object latitude,
            Object longitude,
            String storeLogo) {
        String storeId = customerStoreId(vendorId);
        Object resolvedLat = latitude != null ? latitude : defaultLatForLocation(location);
        Object resolvedLng = longitude != null ? longitude : defaultLngForLocation(location);
        try {
            try {
                jdbcTemplate.update(
                        "DELETE FROM store_details WHERE vendor_id = ? AND store_id <> ?",
                        vendorId, storeId
                );
            } catch (Exception ignored) {
                jdbcTemplate.update(
                        "UPDATE store_details SET status = 'INACTIVE' WHERE vendor_id = ? AND store_id <> ?",
                        vendorId, storeId
                );
            }
            try {
                jdbcTemplate.update(
                        "DELETE FROM event WHERE vendor_id = ? AND category_name = 'Stores' AND id <> ?",
                        vendorId, storeId
                );
            } catch (Exception ignored) {
                jdbcTemplate.update(
                        "UPDATE event SET event_status = 'INACTIVE' WHERE vendor_id = ? AND category_name = 'Stores' AND id <> ?",
                        vendorId, storeId
                );
            }
            List<String> existingGallery = jdbcTemplate.queryForList(
                    "SELECT photo_url FROM store_photos WHERE vendor_id = ? AND COALESCE(UPPER(photo_type), 'GALLERY') <> 'CATALOGUE' ORDER BY display_order ASC",
                    String.class, vendorId
            );
            String imagesJson = !existingGallery.isEmpty()
                    ? objectMapper.writeValueAsString(existingGallery)
                    : ((storeLogo != null && !storeLogo.isBlank())
                            ? objectMapper.writeValueAsString(List.of(storeLogo))
                            : "[]");

            int updatedEvent = jdbcTemplate.update(
                    "UPDATE event SET event_name = ?, event_location = ?, event_description = ?, category_name = 'Stores', event_status = 'ACTIVE', latitude = COALESCE(?, latitude, ?), longitude = COALESCE(?, longitude, ?), event_images = CASE WHEN ? IS NOT NULL THEN ? ELSE event_images END, updated_at = NOW(), updated_by = ? WHERE id = ?",
                    storeName, location, storeDescription, latitude, resolvedLat, longitude, resolvedLng, storeLogo, imagesJson, vendorId, storeId
            );
            if (updatedEvent == 0) {
                jdbcTemplate.update(
                        "INSERT INTO event (id, vendor_id, event_name, event_location, event_description, category_name, event_status, latitude, longitude, event_images, created_at, created_by) VALUES (?, ?, ?, ?, ?, 'Stores', 'ACTIVE', ?, ?, ?, NOW(), ?)",
                        storeId, vendorId, storeName, location, storeDescription, resolvedLat, resolvedLng, imagesJson, vendorId
                );
            }

            int updatedDetails = jdbcTemplate.update(
                    "UPDATE store_details SET vendor_id = ?, store_name = ?, store_category = ?, store_location = ?, short_description = ?, about_store = ?, store_logo = CASE WHEN ? IS NOT NULL THEN ? ELSE store_logo END, status = 'ACTIVE', updated_at = NOW(), updated_by = ? WHERE store_id = ?",
                    vendorId, storeName, storeCategory, location, shortDescription, storeDescription, storeLogo, storeLogo, vendorId, storeId
            );
            if (updatedDetails == 0) {
                jdbcTemplate.update(
                        "INSERT INTO store_details (store_id, vendor_id, store_name, store_category, store_location, short_description, about_store, store_logo, rating, review_count, status, created_at, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0.0, 0, 'ACTIVE', NOW(), ?)",
                        storeId, vendorId, storeName, storeCategory, location, shortDescription, storeDescription, storeLogo, vendorId
                );
            }
        } catch (Exception ex) {
            logger.warn("Failed to sync store {} to customer tables: {}", vendorId, ex.getMessage());
        }
    }

    public void syncProduct(Product p) {
        if (p == null || p.getProductId() == null || p.getProductId().isBlank()) return;
        String subcategory = (p.getSubcategory() != null && !p.getSubcategory().isBlank()) ? p.getSubcategory() : "GENERAL";
        java.math.BigDecimal price = p.getPrice() != null ? p.getPrice() : java.math.BigDecimal.ZERO;
        String actor = (p.getVendorId() != null && !p.getVendorId().isBlank()) ? p.getVendorId() : "VENDOR";
        try {
            int updated = jdbcTemplate.update(
                    "UPDATE store_product SET vendor_id = ?, subcategory_id = ?, product_name = ?, short_description = ?, product_description = ?, sku = ?, brand = ?, product_location = ?, product_tags = ?, product_price = ?, original_price = ?, stock_status = ?, available_quantity = ?, product_image = ?, status = 'ACTIVE', updated_at = NOW(), updated_by = ? WHERE product_id = ?",
                    p.getVendorId(), subcategory, p.getProductName(), p.getDescription(), p.getDescription(),
                    p.getSku(), p.getBrand(), p.getProductLocation(), p.getTags(), price, p.getOriginalPrice(),
                    p.getStockStatus(), p.getStockQuantity(), p.getProductImage(), actor, p.getProductId()
            );
            if (updated == 0) {
                jdbcTemplate.update(
                        "INSERT INTO store_product (product_id, vendor_id, subcategory_id, product_name, short_description, product_description, sku, brand, product_location, product_tags, product_price, original_price, stock_status, available_quantity, product_image, rating, review_count, status, created_at, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0.0, 0, 'ACTIVE', NOW(), ?)",
                        p.getProductId(), p.getVendorId(), subcategory, p.getProductName(), p.getDescription(),
                        p.getDescription(), p.getSku(), p.getBrand(), p.getProductLocation(), p.getTags(), price, p.getOriginalPrice(),
                        p.getStockStatus(), p.getStockQuantity(), p.getProductImage(), actor
                );
            }
        } catch (Exception ex) {
            logger.warn("Failed to sync product {} to store_product: {}", p.getProductId(), ex.getMessage());
        }
    }

    public void deleteProduct(String productId) {
        if (productId == null || productId.isBlank()) return;
        try {
            jdbcTemplate.update("DELETE FROM store_product WHERE product_id = ?", productId);
        } catch (Exception ex) {
            logger.warn("Failed to delete product {} from store_product: {}", productId, ex.getMessage());
        }
    }

    public void syncCategory(ProductCategory cat) {
        if (cat == null || cat.getCategoryId() == null || cat.getCategoryId().isBlank()) return;
        String status = (cat.getStatus() != null && !cat.getStatus().isBlank()) ? cat.getStatus().toUpperCase() : "ACTIVE";
        String actor = (cat.getVendorId() != null && !cat.getVendorId().isBlank()) ? cat.getVendorId() : "VENDOR";
        try {
            int updated = jdbcTemplate.update(
                    "UPDATE store_category SET category_name = ?, category_description = ?, location = ?, image = ?, status = ?, updated_at = NOW(), updated_by = ? WHERE category_id = ?",
                    cat.getCategoryName(), cat.getDescription(), cat.getLocation(), cat.getImage(), status, actor, cat.getCategoryId()
            );
            if (updated == 0) {
                jdbcTemplate.update(
                        "INSERT INTO store_category (category_id, category_name, category_description, location, image, rating, review_count, status, created_at, created_by) VALUES (?, ?, ?, ?, ?, 0.0, 0, ?, NOW(), ?)",
                        cat.getCategoryId(), cat.getCategoryName(), cat.getDescription(), cat.getLocation(), cat.getImage(), status, actor
                );
            }
        } catch (Exception ex) {
            logger.warn("Failed to sync category {} to store_category: {}", cat.getCategoryId(), ex.getMessage());
        }
    }

    public void deleteCategory(String categoryId) {
        if (categoryId == null || categoryId.isBlank()) return;
        try {
            jdbcTemplate.update("DELETE FROM store_category WHERE category_id = ?", categoryId);
        } catch (Exception ex) {
            logger.warn("Failed to delete category {} from store_category: {}", categoryId, ex.getMessage());
        }
    }

    public void syncStorePhotos(String vendorId, List<String> galleryUrls, List<String> catalogueUrls) {
        if (vendorId == null || vendorId.isBlank()) return;
        try {
            String storeId = customerStoreId(vendorId);
            String eventImagesJson = objectMapper.writeValueAsString(galleryUrls != null ? galleryUrls : List.of());
            String catalogueJson = objectMapper.writeValueAsString(catalogueUrls != null ? catalogueUrls : List.of());
            jdbcTemplate.update("UPDATE event SET event_images = ? WHERE id = ?", eventImagesJson, storeId);
            jdbcTemplate.update("UPDATE store_details SET catalogue = ?, updated_at = NOW() WHERE store_id = ?", catalogueJson, storeId);
        } catch (Exception ex) {
            logger.warn("Failed to sync store photos for {} to customer tables: {}", vendorId, ex.getMessage());
        }
    }

    public void syncOffer(Offers offer) {
        if (offer == null || offer.getOfferId() == null || offer.getVendorId() == null) return;
        String storeId = customerStoreId(offer.getVendorId());
        String status = offer.getStatus() != null ? offer.getStatus().toUpperCase() : "ACTIVE";
        try {
            int updated = jdbcTemplate.update(
                    "UPDATE offer SET offer_title = ?, offer_description = ?, start_time = ?, end_time = ?, start_date = ?, end_date = ?, valid_all_day = ?, slots_left = ?, booking_required = ?, status = ?, updated_at = NOW(), updated_by = ? WHERE offer_id = ?",
                    offer.getOfferTitle(), offer.getOfferDescription(), offer.getStartTime(), offer.getEndTime(),
                    offer.getStartDate(), offer.getEndDate(), offer.getValidAllDay(), offer.getSlotsLeft(),
                    offer.getBookingRequired(), status, offer.getVendorId(), offer.getOfferId()
            );
            if (updated == 0) {
                jdbcTemplate.update(
                        "INSERT INTO offer (offer_id, id, offer_title, offer_description, start_time, end_time, start_date, end_date, valid_all_day, slots_left, booking_required, status, created_at, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), ?)",
                        offer.getOfferId(), storeId, offer.getOfferTitle(), offer.getOfferDescription(),
                        offer.getStartTime(), offer.getEndTime(), offer.getStartDate(), offer.getEndDate(),
                        offer.getValidAllDay(), offer.getSlotsLeft(), offer.getBookingRequired(), status, offer.getVendorId()
                );
            }
        } catch (Exception ex) {
            logger.warn("Failed to sync offer {} to customer offer table: {}", offer.getOfferId(), ex.getMessage());
        }
    }

    public void deleteOffer(String offerId) {
        if (offerId == null || offerId.isBlank()) return;
        try {
            jdbcTemplate.update("DELETE FROM offer WHERE offer_id = ?", offerId);
        } catch (Exception ex) {
            logger.warn("Failed to delete offer {} from customer offer table: {}", offerId, ex.getMessage());
        }
    }

    private static double defaultLatForLocation(String location) {
        String loc = location == null ? "" : location.toLowerCase();
        if (loc.contains("bangalore") || loc.contains("bengaluru")) return 12.9716;
        if (loc.contains("mumbai")) return 19.0760;
        if (loc.contains("delhi")) return 28.6139;
        if (loc.contains("hyderabad")) return 17.3850;
        if (loc.contains("coimbatore")) return 11.0168;
        if (loc.contains("madurai")) return 9.9252;
        return 13.0827; // Chennai default
    }

    private static double defaultLngForLocation(String location) {
        String loc = location == null ? "" : location.toLowerCase();
        if (loc.contains("bangalore") || loc.contains("bengaluru")) return 77.5946;
        if (loc.contains("mumbai")) return 72.8777;
        if (loc.contains("delhi")) return 77.2090;
        if (loc.contains("hyderabad")) return 78.4867;
        if (loc.contains("coimbatore")) return 76.9558;
        if (loc.contains("madurai")) return 78.1198;
        return 80.2707; // Chennai default
    }

    private static String joinNonBlank(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(part.trim());
            }
        }
        return sb.toString();
    }
}
