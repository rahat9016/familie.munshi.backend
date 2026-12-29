package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.SizeRangeRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.SizeLibraryResponses.SizeRangeResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.SizeRangeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Size Library: Size Ranges", description = "Size picks, grading rows and approval")
@RestController
@RequestMapping(API_BASE + SIZE_RANGES)
@RequiredArgsConstructor
public class SizeRangeController {

    private final SizeRangeService sizeRangeService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_VIEW')")
    @GetMapping
    @Operation(summary = "All rows in display order (small library list, not paged).")
    public ResponseEntity<SuccessResponse<List<SizeRangeResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Size ranges retrieved successfully", sizeRangeService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; appended at the end of the list.")
    public ResponseEntity<SuccessResponse<SizeRangeResponse>> create(@Valid @RequestBody SizeRangeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Size range created successfully", sizeRangeService.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; null fields are kept.")
    public ResponseEntity<SuccessResponse<SizeRangeResponse>> update(@PathVariable UUID id, @Valid @RequestBody SizeRangeRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Size range updated successfully", sizeRangeService.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_CREATE')")
    @PostMapping(ID + DUPLICATE)
    @Operation(summary = "Copy as a new row named \"… (copy)\".")
    public ResponseEntity<SuccessResponse<SizeRangeResponse>> duplicate(@PathVariable UUID id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Size range duplicated successfully", sizeRangeService.duplicate(id)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its comments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        sizeRangeService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Size range deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<SizeRangeResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Size ranges reordered successfully", sizeRangeService.reorder(request.getIds())));
    }
}
