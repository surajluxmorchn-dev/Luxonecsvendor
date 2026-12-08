
package app.service.impl;

import app.dao.StoreDetailsDao;
import app.dto.StoreDetailsRequest;
import app.service.StoreDetailsService;
import app.service.StoreUserSyncService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StoreDetailsServiceImpl implements StoreDetailsService {

    private final StoreDetailsDao storeDetailsDao;
    private final StoreUserSyncService storeUserSyncService;

    public StoreDetailsServiceImpl(
            StoreDetailsDao storeDetailsDao,
            StoreUserSyncService storeUserSyncService) {
        this.storeDetailsDao = storeDetailsDao;
        this.storeUserSyncService = storeUserSyncService;
    }

    @Override
    @Transactional
    public boolean updateStoreDetails(
            String vendorId,
            StoreDetailsRequest request) {

        if (vendorId == null || vendorId.isBlank()) {
            throw new IllegalArgumentException("Vendor ID is required");
        }

        if (request == null) {
            throw new IllegalArgumentException("Request body is required");
        }

        if (request.storeName() == null ||
                request.storeName().isBlank()) {
            throw new IllegalArgumentException("Store name is required");
        }

        if (request.city() == null || request.city().isBlank()) {
            throw new IllegalArgumentException("City is required");
        }

        if (request.postalCode() == null ||
                request.postalCode().isBlank()) {
            throw new IllegalArgumentException("Postal code is required");
        }

        int result = storeDetailsDao.updateStoreDetails(
                vendorId,
                request
        );

        if (result == 0) {
            throw new IllegalArgumentException(
                    "Store details not found for vendor ID: " + vendorId
            );
        }

        storeUserSyncService.syncStoreDetails(vendorId, request);
        return true;
    }
}
