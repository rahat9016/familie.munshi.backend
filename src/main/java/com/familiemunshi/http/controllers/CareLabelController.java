package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.CareLabelRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.CareLabelResponses.CareLabelResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.CareLabelService;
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

@Tag(name = "Care Labels: Care Info", description = "Care label catalog used by BOM → Care & Composition")
@RestController
@RequestMapping(API_BASE + CARE_LABELS)
@RequiredArgsConstructor
public class CareLabelController {

    private final CareLabelService careLabelService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_VIEW')")
    @GetMapping
    @Operation(summary = "All rows in display order.")
    public ResponseEntity<SuccessResponse<List<CareLabelResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Care labels retrieved successfully", careLabelService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; appended at the end of the list.")
    public ResponseEntity<SuccessResponse<CareLabelResponse>> create(@Valid @RequestBody CareLabelRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Care label created successfully", careLabelService.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; null fields are kept.")
    public ResponseEntity<SuccessResponse<CareLabelResponse>> update(@PathVariable UUID id, @Valid @RequestBody CareLabelRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Care label updated successfully", careLabelService.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its comments and attachments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        careLabelService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Care label deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<CareLabelResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Care labels reordered successfully", careLabelService.reorder(request.getIds())));
    }
}
