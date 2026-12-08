
package app.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import app.dao.ActivityListingDao;
import app.dto.ActivityListingRequest;
import app.dto.ActivityListingResponse;
import app.service.ActivityListingService;

@Service
public class ActivityListingServiceImpl
        implements ActivityListingService {

    private final ActivityListingDao activityListingDao;

    public ActivityListingServiceImpl(
            ActivityListingDao activityListingDao) {

        this.activityListingDao = activityListingDao;
    }

    @Override
    public List<ActivityListingResponse> getAllActivities() {

        return activityListingDao.getAllActivities();
    }

    @Override
    public List<ActivityListingResponse> searchActivities(
            ActivityListingRequest request) {

        return activityListingDao.searchActivities(request);
    }
}
