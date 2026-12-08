
package app.dao;

import java.util.List;

import app.dto.ActivityWorkingHoursRequest;
import app.dto.ActivityWorkingHoursResponse;

public interface ActivityWorkingHoursDao {

    List<ActivityWorkingHoursResponse> saveWorkingHours(
            Long vendorCategoryId,
            List<ActivityWorkingHoursRequest> requests);

    List<ActivityWorkingHoursResponse> getWorkingHours(
            Long vendorCategoryId);
}
