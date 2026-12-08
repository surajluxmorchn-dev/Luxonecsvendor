package app.service.impl;

import app.dao.DiningDetailsDao;
import app.dto.DiningDetailsRequest;
import app.entity.DiningDetails;
import app.service.DiningDetailsService;
import app.service.DiningUserSyncService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DiningDetailsServiceImpl
        implements DiningDetailsService {

    private final DiningDetailsDao diningDetailsDao;
    private final DiningUserSyncService diningUserSyncService;

    public DiningDetailsServiceImpl(
            DiningDetailsDao diningDetailsDao,
            DiningUserSyncService diningUserSyncService) {

        this.diningDetailsDao = diningDetailsDao;
        this.diningUserSyncService = diningUserSyncService;
    }

    @Override
    public DiningDetails getDiningDetails(String vendorId) {
        if (vendorId == null || vendorId.isBlank()) {
            throw new IllegalArgumentException("Vendor ID is required");
        }
        return diningDetailsDao.getDiningDetails(vendorId);
    }

    @Override
    @Transactional
    public boolean updateDiningDetails(
            String vendorId,
            DiningDetailsRequest request) {

        if (vendorId == null || vendorId.isBlank()) {
            throw new IllegalArgumentException(
                    "Vendor ID is required");
        }

        if (request == null ||
                request.restaurantName() == null ||
                request.restaurantName().isBlank()) {

            throw new IllegalArgumentException(
                    "Restaurant name is required");
        }

        int result = diningDetailsDao.updateDiningDetails(vendorId, request);

        if (result == 0) {
            result = diningDetailsDao.insertDiningDetails(vendorId, request);
        }

        if (result == 0) {
            throw new IllegalStateException("Unable to save Dining details");
        }

        diningUserSyncService.syncDiningProfile(vendorId, request);

        return true;
    }
}
