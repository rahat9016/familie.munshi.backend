package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.SizeRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.SizeLibraryResponses.SizeResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.SizeService;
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

@Tag(name = "Size Library: Sizes", description = "Sizes with regional labels")
@RestController
@RequestMapping(API_BASE + SIZES)
@RequiredArgsConstructor
public class SizeController {

    private final SizeService sizeService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_VIEW')")
    @GetMapping
    @Operation(summary = "All rows in display order (small library list, not paged).")
    public ResponseEntity<SuccessResponse<List<SizeResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Sizes retrieved successfully", sizeService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; appended at the end of the list.")
    public ResponseEntity<SuccessResponse<SizeResponse>> create(@Valid @RequestBody SizeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Size created successfully", sizeService.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; null fields are kept.")
    public ResponseEntity<SuccessResponse<SizeResponse>> update(@PathVariable UUID id, @Valid @RequestBody SizeRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Size updated successfully", sizeService.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its comments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        sizeService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Size deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<SizeResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Sizes reordered successfully", sizeService.reorder(request.getIds())));
    }
}
