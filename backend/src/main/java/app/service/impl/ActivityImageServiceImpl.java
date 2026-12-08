
package app.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import app.dao.ActivityImageDao;
import app.dto.ActivityImageRequest;
import app.dto.ActivityImageResponse;
import app.service.ActivityImageService;
import app.util.FileStorageUtil;

@Service
public class ActivityImageServiceImpl implements ActivityImageService {

    private final ActivityImageDao activityImageDao;
    private final FileStorageUtil fileStorageUtil;

    public ActivityImageServiceImpl(
            ActivityImageDao activityImageDao,
            FileStorageUtil fileStorageUtil) {
        this.activityImageDao = activityImageDao;
        this.fileStorageUtil = fileStorageUtil;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivityImageResponse addImage(ActivityImageRequest request) {

        if (request == null) {
            throw new IllegalArgumentException("Image request is required");
        }

        if (request.getActivityId() == null
                || request.getActivityId().isBlank()) {
            throw new IllegalArgumentException("Activity ID is required");
        }

        if (request.getImageUrl() == null
                || request.getImageUrl().isBlank()) {
            throw new IllegalArgumentException("Image URL is required");
        }

        request.setImageUrl(fileStorageUtil.saveIfDataUrl(
                request.getImageUrl(), "activities", "activity"));

        if (request.getImageUrl().length() > 1000) {
            throw new IllegalArgumentException(
                    "Image URL cannot exceed 1000 characters");
        }

        ActivityImageResponse response = activityImageDao.addImage(request);

        if (response == null) {
            throw new IllegalStateException("Failed to save activity image");
        }

        response.setMessage("Activity image added successfully");

        return response;
    }

    @Override
    public List<ActivityImageResponse> getImagesByActivityId(
            String activityId) {

        if (activityId == null || activityId.isBlank()) {
            throw new IllegalArgumentException("Activity ID is required");
        }

        return activityImageDao.getImagesByActivityId(activityId);
    }

    @Override
    public ActivityImageResponse getImageById(Long imageId) {

        if (imageId == null || imageId <= 0) {
            throw new IllegalArgumentException("Valid image ID is required");
        }

        ActivityImageResponse response =
                activityImageDao.getImageById(imageId);

        if (response == null) {
            throw new IllegalArgumentException(
                    "Activity image not found: " + imageId);
        }

        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteImage(Long imageId) {

        if (imageId == null || imageId <= 0) {
            throw new IllegalArgumentException("Valid image ID is required");
        }

        boolean deleted = activityImageDao.deleteImage(imageId);

        if (!deleted) {
            throw new IllegalArgumentException(
                    "Activity image not found: " + imageId);
        }

        return true;
    }
}
