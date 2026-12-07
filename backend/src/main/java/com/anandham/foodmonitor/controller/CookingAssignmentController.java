package com.anandham.foodmonitor.controller;

import com.anandham.foodmonitor.dto.CookingAssignmentDto;
import com.anandham.foodmonitor.dto.GenerateScheduleRequest;
import com.anandham.foodmonitor.dto.ManualBulkCookingAssignmentRequest;
import com.anandham.foodmonitor.dto.ManualCookingAssignmentRequest;
import com.anandham.foodmonitor.dto.ReassignCookRequest;
import com.anandham.foodmonitor.dto.ScheduleGenerationResponse;
import com.anandham.foodmonitor.dto.UpdateAssignmentStatusRequest;
import com.anandham.foodmonitor.service.CookingRotationService;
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
@RequestMapping("/api/cooking-assignments")
@Tag(name = "Cooking Assignments", description = "Fair cooking rotation generation, reassignment, and status updates")
public class CookingAssignmentController {

    private final CookingRotationService cookingRotationService;

    public CookingAssignmentController(CookingRotationService cookingRotationService) {
        this.cookingRotationService = cookingRotationService;
    }

    @GetMapping
    @Operation(summary = "List cooking assignments within an optional date range")
    public ResponseEntity<List<CookingAssignmentDto>> listAssignments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(cookingRotationService.getAssignments(from, to));
    }

    @GetMapping("/today")
    @Operation(summary = "Get today's cooking assignment and assigned cooks")
    public ResponseEntity<CookingAssignmentDto> getTodayAssignment() {
        CookingAssignmentDto today = cookingRotationService.getTodayAssignment();
        return today != null ? ResponseEntity.ok(today) : ResponseEntity.noContent().build();
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('MEMBER')")
    @Operation(summary = "Get the logged-in member's cooking assignments")
    public ResponseEntity<List<CookingAssignmentDto>> getMyAssignments() {
        return ResponseEntity.ok(cookingRotationService.getMyAssignments());
    }

    @PostMapping("/generate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Generate fair automatic cooking assignments for a date range")
    public ResponseEntity<ScheduleGenerationResponse<CookingAssignmentDto>> generateSchedule(
            @Valid @RequestBody GenerateScheduleRequest request) {
        return ResponseEntity.ok(cookingRotationService.generateSchedule(request));
    }

    @PostMapping("/manual")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Manually assign or update 1 to 3 cooks for a specific date")
    public ResponseEntity<CookingAssignmentDto> assignManual(
            @Valid @RequestBody ManualCookingAssignmentRequest request) {
        return ResponseEntity.ok(cookingRotationService.assignManual(request));
    }

    @PostMapping("/manual-bulk")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Manually assign or update cooking schedules across multiple dates")
    public ResponseEntity<List<CookingAssignmentDto>> assignManualBulk(
            @Valid @RequestBody ManualBulkCookingAssignmentRequest request) {
        return ResponseEntity.ok(cookingRotationService.assignManualBulk(request));
    }

    @PutMapping("/{id}/reassign")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Replace one assigned cook on a cooking assignment")
    public ResponseEntity<CookingAssignmentDto> reassignCook(
            @PathVariable Long id,
            @Valid @RequestBody ReassignCookRequest request) {
        return ResponseEntity.ok(cookingRotationService.reassignCook(id, request));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update completion status of a cooking assignment (Admin or assigned cook)")
    public ResponseEntity<CookingAssignmentDto> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAssignmentStatusRequest request) {
        return ResponseEntity.ok(cookingRotationService.updateStatus(id, request));
    }
}
