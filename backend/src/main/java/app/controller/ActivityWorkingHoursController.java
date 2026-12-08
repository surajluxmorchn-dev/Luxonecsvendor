
package app.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import app.dto.ActivityWorkingHoursRequest;
import app.dto.ActivityWorkingHoursResponse;
import app.service.ActivityWorkingHoursService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/activities/working-hours")
public class ActivityWorkingHoursController {

    private final ActivityWorkingHoursService workingHoursService;

    public ActivityWorkingHoursController(
            ActivityWorkingHoursService workingHoursService) {
        this.workingHoursService = workingHoursService;
    }

    // SAVE OR UPDATE WEEKLY WORKING HOURS
    @PostMapping("/{vendorCategoryId}")
    public ResponseEntity<List<ActivityWorkingHoursResponse>>
            saveWorkingHours(
                    @PathVariable Long vendorCategoryId,
                    @Valid @RequestBody
                    List<ActivityWorkingHoursRequest> requests) {

        return ResponseEntity.ok(
                workingHoursService.saveWorkingHours(
                        vendorCategoryId, requests));
    }

    // GET WEEKLY WORKING HOURS
    @GetMapping("/{vendorCategoryId}")
    public ResponseEntity<List<ActivityWorkingHoursResponse>>
            getWorkingHours(
                    @PathVariable Long vendorCategoryId) {

        return ResponseEntity.ok(
                workingHoursService.getWorkingHours(vendorCategoryId));
    }
}
