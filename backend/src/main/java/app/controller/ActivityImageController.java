
package app.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import app.dto.ActivityImageRequest;
import app.dto.ActivityImageResponse;
import app.service.ActivityImageService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/activities/images")
public class ActivityImageController {

    private final ActivityImageService activityImageService;

    public ActivityImageController(
            ActivityImageService activityImageService) {
        this.activityImageService = activityImageService;
    }

    // Add an image to an activity
    @PostMapping
    public ResponseEntity<ActivityImageResponse> addImage(
            @Valid @RequestBody ActivityImageRequest request) {

        ActivityImageResponse response =
                activityImageService.addImage(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Get all images for a particular activity
    @GetMapping("/activity/{activityId}")
    public ResponseEntity<List<ActivityImageResponse>> getImagesByActivityId(
            @PathVariable String activityId) {

        List<ActivityImageResponse> images =
                activityImageService.getImagesByActivityId(activityId);

        return ResponseEntity.ok(images);
    }

    // Get an individual image by image ID
    @GetMapping("/{imageId}")
    public ResponseEntity<ActivityImageResponse> getImageById(
            @PathVariable Long imageId) {

        ActivityImageResponse response =
                activityImageService.getImageById(imageId);

        return ResponseEntity.ok(response);
    }

    // Delete an image
    @DeleteMapping("/{imageId}")
    public ResponseEntity<String> deleteImage(
            @PathVariable Long imageId) {

        activityImageService.deleteImage(imageId);

        return ResponseEntity.ok(
                "Activity image deleted successfully");
    }
}
