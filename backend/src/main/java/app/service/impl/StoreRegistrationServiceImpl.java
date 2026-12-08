
package app.service.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import app.dao.StoreRegistrationDAO;
import app.entity.StoreRegistration;
import app.exception.DuplicateVendorException;
import app.service.StoreRegistrationService;
import app.service.StoreUserSyncService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class StoreRegistrationServiceImpl
        implements StoreRegistrationService {

    private final StoreRegistrationDAO storeRegistrationDAO;
    private final StoreUserSyncService storeUserSyncService;

    // Create Store
    @Override
    public int saveStore(StoreRegistration store) {

        if (storeRegistrationDAO.findByVendorId(store.getVendorId()).isPresent()) {
            throw new DuplicateVendorException(
                    "Vendor ID already exists: " + store.getVendorId()
            );
        }

        int result = storeRegistrationDAO.save(store);
        if (result > 0) {
            storeUserSyncService.syncStore(store);
        }
        return result;
    }

    // Get All Stores
    @Override
    public List<StoreRegistration> getAllStores() {

        return storeRegistrationDAO.findAll();
    }

    // Get Store By Vendor ID
    @Override
    public Optional<StoreRegistration> getStoreByVendorId(String vendorId) {

        return storeRegistrationDAO.findByVendorId(vendorId);
    }

    // Update Store
    @Override
    public int updateStore(StoreRegistration store) {

        int result = storeRegistrationDAO.update(store);
        if (result > 0) {
            storeUserSyncService.syncStore(store);
        }
        return result;
    }

    // Delete Store
    @Override
    public int deleteStore(String vendorId) {

        return storeRegistrationDAO.deleteByVendorId(vendorId);
    }
}
