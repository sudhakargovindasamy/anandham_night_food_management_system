package com.anandham.foodmonitor.controller;

import com.anandham.foodmonitor.dto.FoodRecordDto;
import com.anandham.foodmonitor.dto.UpsertFoodRecordRequest;
import com.anandham.foodmonitor.service.FoodService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/food")
@Tag(name = "Daily Food", description = "Daily night meal planning and food item management")
public class FoodController {

    private final FoodService foodService;

    public FoodController(FoodService foodService) {
        this.foodService = foodService;
    }

    @GetMapping("/today")
    @Operation(summary = "Get today's planned food record and items")
    public ResponseEntity<FoodRecordDto> getTodayFood() {
        return ResponseEntity.ok(foodService.getByDate(LocalDate.now()));
    }

    @GetMapping("/{date}")
    @Operation(summary = "Get food record for a specific date")
    public ResponseEntity<FoodRecordDto> getFoodByDate(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(foodService.getByDate(date));
    }

    @GetMapping
    @Operation(summary = "List food records within an optional date range")
    public ResponseEntity<List<FoodRecordDto>> listFoodByDateRange(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(foodService.getByDateRange(from, to));
    }

    @PutMapping("/{date}")
    @Operation(summary = "Create or update meal info and food items for a date (Admin or assigned cook)")
    public ResponseEntity<FoodRecordDto> upsertFoodRecord(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Valid @RequestBody UpsertFoodRecordRequest request) {
        return ResponseEntity.ok(foodService.upsertFoodRecord(date, request));
    }
}
