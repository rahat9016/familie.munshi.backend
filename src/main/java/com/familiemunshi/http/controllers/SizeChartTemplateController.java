package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.SizeChartTemplateRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.SizeLibraryResponses.SizeChartTemplateResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.SizeChartTemplateService;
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

@Tag(name = "Size Library: Size Chart Templates", description = "Measurement chart templates; documents via /attachments/SIZE_CHART_TEMPLATE/{id}")
@RestController
@RequestMapping(API_BASE + SIZE_CHART_TEMPLATES)
@RequiredArgsConstructor
public class SizeChartTemplateController {

    private final SizeChartTemplateService sizeChartTemplateService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_VIEW')")
    @GetMapping
    @Operation(summary = "All rows in display order (small library list, not paged).")
    public ResponseEntity<SuccessResponse<List<SizeChartTemplateResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Size chart templates retrieved successfully", sizeChartTemplateService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_VIEW')")
    @GetMapping(ID)
    @Operation(summary = "One size chart template with rows, documents and comments.")
    public ResponseEntity<SuccessResponse<SizeChartTemplateResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(SuccessResponse.of("Size chart template retrieved successfully", sizeChartTemplateService.get(id)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; appended at the end of the list.")
    public ResponseEntity<SuccessResponse<SizeChartTemplateResponse>> create(@Valid @RequestBody SizeChartTemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Size chart template created successfully", sizeChartTemplateService.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; null fields are kept.")
    public ResponseEntity<SuccessResponse<SizeChartTemplateResponse>> update(@PathVariable UUID id, @Valid @RequestBody SizeChartTemplateRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Size chart template updated successfully", sizeChartTemplateService.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_CREATE')")
    @PostMapping(ID + DUPLICATE)
    @Operation(summary = "Copy as a new row named \"… (copy)\".")
    public ResponseEntity<SuccessResponse<SizeChartTemplateResponse>> duplicate(@PathVariable UUID id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Size chart template duplicated successfully", sizeChartTemplateService.duplicate(id)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its comments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        sizeChartTemplateService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Size chart template deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<SizeChartTemplateResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Size chart templates reordered successfully", sizeChartTemplateService.reorder(request.getIds())));
    }
}
