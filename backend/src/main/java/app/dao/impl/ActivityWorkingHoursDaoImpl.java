
package app.dao.impl;

import java.sql.Time;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import app.dao.ActivityWorkingHoursDao;
import app.dto.ActivityWorkingHoursRequest;
import app.dto.ActivityWorkingHoursResponse;
import app.mapper.ActivityWorkingHoursMapper;

@Repository
public class ActivityWorkingHoursDaoImpl
        implements ActivityWorkingHoursDao {

    private final JdbcTemplate jdbcTemplate;
    private final ActivityWorkingHoursMapper mapper;

    @Value("${activity.working.hours.check.category}")
    private String checkCategoryQuery;

    @Value("${activity.working.hours.check.day}")
    private String checkDayQuery;

    @Value("${activity.working.hours.insert}")
    private String insertQuery;

    @Value("${activity.working.hours.update}")
    private String updateQuery;

    @Value("${activity.working.hours.get}")
    private String getQuery;

    public ActivityWorkingHoursDaoImpl(
            JdbcTemplate jdbcTemplate,
            ActivityWorkingHoursMapper mapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.mapper = mapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<ActivityWorkingHoursResponse> saveWorkingHours(
            Long vendorCategoryId,
            List<ActivityWorkingHoursRequest> requests) {

        Integer categoryCount = jdbcTemplate.queryForObject(
                checkCategoryQuery,
                Integer.class,
                vendorCategoryId);

        if (categoryCount == null || categoryCount == 0) {
            throw new IllegalArgumentException(
                    "Vendor category not found: " + vendorCategoryId);
        }

        for (ActivityWorkingHoursRequest request : requests) {

            Time openTime = request.isClosed()
                    ? null : Time.valueOf(request.getOpenTime());

            Time closeTime = request.isClosed()
                    ? null : Time.valueOf(request.getCloseTime());

            Integer dayCount = jdbcTemplate.queryForObject(
                    checkDayQuery,
                    Integer.class,
                    vendorCategoryId,
                    request.getDayOfWeek());

            if (dayCount != null && dayCount > 0) {

                jdbcTemplate.update(
                        updateQuery,
                        openTime,
                        closeTime,
                        request.isClosed(),
                        vendorCategoryId,
                        request.getDayOfWeek());

            } else {

                jdbcTemplate.update(
                        insertQuery,
                        vendorCategoryId,
                        request.getDayOfWeek(),
                        openTime,
                        closeTime,
                        request.isClosed());
            }
        }

        return getWorkingHours(vendorCategoryId);
    }

    @Override
    public List<ActivityWorkingHoursResponse> getWorkingHours(
            Long vendorCategoryId) {

        return jdbcTemplate.query(
                getQuery,
                mapper,
                vendorCategoryId);
    }
}
