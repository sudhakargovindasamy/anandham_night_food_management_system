package com.anandham.foodmonitor.controller;

import com.anandham.foodmonitor.dto.AssignmentHistoryDto;
import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.service.HistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/history")
@Tag(name = "Assignment History", description = "Immutable audit trail of cooking and cleaning assignments")
public class HistoryController {

    private final HistoryService historyService;

    public HistoryController(HistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    @Operation(summary = "Query assignment history (members see only their own records)")
    public ResponseEntity<List<AssignmentHistoryDto>> searchHistory(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) AssignmentType type) {
        return ResponseEntity.ok(historyService.searchHistory(from, to, memberId, type));
    }
}
