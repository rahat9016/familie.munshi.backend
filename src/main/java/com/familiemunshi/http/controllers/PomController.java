package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.PomRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.SizeLibraryResponses.PomResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.PomService;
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

@Tag(name = "Size Library: POMs", description = "Points of measure")
@RestController
@RequestMapping(API_BASE + POMS)
@RequiredArgsConstructor
public class PomController {

    private final PomService pomService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_VIEW')")
    @GetMapping
    @Operation(summary = "All rows in display order (small library list, not paged).")
    public ResponseEntity<SuccessResponse<List<PomResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("POMs retrieved successfully", pomService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; appended at the end of the list.")
    public ResponseEntity<SuccessResponse<PomResponse>> create(@Valid @RequestBody PomRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("POM created successfully", pomService.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; null fields are kept.")
    public ResponseEntity<SuccessResponse<PomResponse>> update(@PathVariable UUID id, @Valid @RequestBody PomRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("POM updated successfully", pomService.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its comments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        pomService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("POM deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SIZE_CHART_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<PomResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("POMs reordered successfully", pomService.reorder(request.getIds())));
    }
}
