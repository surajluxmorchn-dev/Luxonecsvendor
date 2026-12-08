
package app.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import app.dao.AddActivityDao;
import app.dto.AddActivityRequest;
import app.dto.AddActivityResponse;
import app.service.AddActivityService;

@Service
public class AddActivityServiceImpl implements AddActivityService {

    private final AddActivityDao addActivityDao;

    public AddActivityServiceImpl(AddActivityDao addActivityDao) {
        this.addActivityDao = addActivityDao;
    }

    @Override
    public AddActivityResponse addActivity(AddActivityRequest request) {
        return addActivityDao.addActivity(request);
    }

    @Override
    public AddActivityResponse getActivityById(String activityId) {
        return addActivityDao.getActivityById(activityId);
    }

    @Override
    public List<AddActivityResponse> getActivitiesByVendorId(String vendorId) {
        return addActivityDao.getActivitiesByVendorId(vendorId);
    }

    @Override
    public AddActivityResponse updateActivity(String activityId, AddActivityRequest request) {
        return addActivityDao.updateActivity(activityId, request);
    }

    @Override
    public boolean deleteActivity(String activityId) {
        return addActivityDao.deleteActivity(activityId);
    }
}
