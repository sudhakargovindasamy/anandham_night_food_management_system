package com.anandham.foodmonitor.controller;

import com.anandham.foodmonitor.dto.AutoGenerateCleaningRequest;
import com.anandham.foodmonitor.dto.CleaningAssignmentDto;
import com.anandham.foodmonitor.dto.CleaningSchedulePreviewDto;
import com.anandham.foodmonitor.dto.GenerateScheduleRequest;
import com.anandham.foodmonitor.dto.ReassignCleanerRequest;
import com.anandham.foodmonitor.dto.RemoveCleaningAssignmentRequest;
import com.anandham.foodmonitor.dto.ScheduleGenerationResponse;
import com.anandham.foodmonitor.dto.UpdateAssignmentStatusRequest;
import com.anandham.foodmonitor.service.CleaningRotationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cleaning-assignments")
@Tag(name = "Cleaning Assignments", description = "Fair kitchen cleaning rotation generation, removal, reassignment, and status updates")
public class CleaningAssignmentController {

    private final CleaningRotationService cleaningRotationService;

    public CleaningAssignmentController(CleaningRotationService cleaningRotationService) {
        this.cleaningRotationService = cleaningRotationService;
    }

    @GetMapping
    @Operation(summary = "List cleaning assignments within an optional date range")
    public ResponseEntity<List<CleaningAssignmentDto>> listAssignments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(cleaningRotationService.getAssignments(from, to));
    }

    @GetMapping("/today")
    @Operation(summary = "Get today's active cleaning assignment")
    public ResponseEntity<CleaningAssignmentDto> getTodayAssignment() {
        CleaningAssignmentDto today = cleaningRotationService.getTodayAssignment();
        return today != null ? ResponseEntity.ok(today) : ResponseEntity.noContent().build();
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('MEMBER')")
    @Operation(summary = "Get the logged-in member's active cleaning assignments")
    public ResponseEntity<List<CleaningAssignmentDto>> getMyAssignments() {
        return ResponseEntity.ok(cleaningRotationService.getMyAssignments());
    }

    @GetMapping("/preview")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Preview active eligible member count and duration for automatic cleaning generation")
    public ResponseEntity<CleaningSchedulePreviewDto> getSchedulePreview() {
        return ResponseEntity.ok(cleaningRotationService.getSchedulePreview());
    }

    @PostMapping("/auto-generate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Automatically generate or reset a cleaning schedule starting Today or Tomorrow based on active member count")
    public ResponseEntity<ScheduleGenerationResponse<CleaningAssignmentDto>> autoGenerateSchedule(
            @Valid @RequestBody AutoGenerateCleaningRequest request) {
        return ResponseEntity.ok(cleaningRotationService.autoGenerateSchedule(request));
    }

    @PostMapping("/generate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Generate fair automatic cleaning assignments for a date range")
    public ResponseEntity<ScheduleGenerationResponse<CleaningAssignmentDto>> generateSchedule(
            @Valid @RequestBody GenerateScheduleRequest request) {
        return ResponseEntity.ok(cleaningRotationService.generateSchedule(request));
    }

    @PostMapping("/{id}/remove")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin-only soft removal of a pending cleaning assignment with audit reason")
    public ResponseEntity<CleaningAssignmentDto> removeAssignment(
            @PathVariable Long id,
            @Valid @RequestBody RemoveCleaningAssignmentRequest request) {
        return ResponseEntity.ok(cleaningRotationService.removeAssignment(id, request));
    }

    @PutMapping("/{id}/reassign")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Reassign a cleaning assignment to another active member")
    public ResponseEntity<CleaningAssignmentDto> reassignCleaner(
            @PathVariable Long id,
            @Valid @RequestBody ReassignCleanerRequest request) {
        return ResponseEntity.ok(cleaningRotationService.reassignCleaner(id, request));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update completion status of a cleaning assignment (Admin or assigned cleaner)")
    public ResponseEntity<CleaningAssignmentDto> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAssignmentStatusRequest request) {
        return ResponseEntity.ok(cleaningRotationService.updateStatus(id, request));
    }
}
