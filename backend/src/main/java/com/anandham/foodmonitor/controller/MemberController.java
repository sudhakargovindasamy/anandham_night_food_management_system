package com.anandham.foodmonitor.controller;

import com.anandham.foodmonitor.dto.CreateMemberRequest;
import com.anandham.foodmonitor.dto.MemberDto;
import com.anandham.foodmonitor.dto.PageResponse;
import com.anandham.foodmonitor.dto.UpdateMemberCredentialsRequest;
import com.anandham.foodmonitor.dto.UpdateMemberRequest;
import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/members")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Members", description = "Hostel member registration, updates, and activation status")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    @Operation(summary = "List members with optional status filter, search term, and pagination")
    public ResponseEntity<PageResponse<MemberDto>> listMembers(
            @RequestParam(required = false) MemberStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(memberService.listMembers(status, search, page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get member details and linked username")
    public ResponseEntity<MemberDto> getMember(@PathVariable Long id) {
        return ResponseEntity.ok(memberService.getMember(id));
    }

    @PostMapping
    @Operation(summary = "Register a new hostel member with optional login account")
    public ResponseEntity<MemberDto> createMember(@Valid @RequestBody CreateMemberRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(memberService.createMember(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing member's details")
    public ResponseEntity<MemberDto> updateMember(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMemberRequest request) {
        return ResponseEntity.ok(memberService.updateMember(id, request));
    }

    @PatchMapping("/{id}/deactivate")
    @Operation(summary = "Deactivate a member and disable their login account while preserving history")
    public ResponseEntity<MemberDto> deactivateMember(@PathVariable Long id) {
        return ResponseEntity.ok(memberService.deactivateMember(id));
    }

    @PatchMapping("/{id}/activate")
    @Operation(summary = "Reactivate an inactive member and re-enable their login account")
    public ResponseEntity<MemberDto> activateMember(@PathVariable Long id) {
        return ResponseEntity.ok(memberService.activateMember(id));
    }

    @PutMapping("/{id}/credentials")
    @Operation(summary = "Provision login credentials or reset username/password for a member")
    public ResponseEntity<MemberDto> updateMemberCredentials(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMemberCredentialsRequest request) {
        return ResponseEntity.ok(memberService.updateMemberCredentials(id, request));
    }
}
