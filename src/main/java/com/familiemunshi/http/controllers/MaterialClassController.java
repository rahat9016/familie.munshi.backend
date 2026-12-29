package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.MaterialClassRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.MaterialResponses.MaterialClassResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.MaterialClassService;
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

@Tag(name = "Materials: Classes", description = "Material classes per material type")
@RestController
@RequestMapping(API_BASE + MATERIAL_CLASSES)
@RequiredArgsConstructor
public class MaterialClassController {

    private final MaterialClassService materialClassService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_VIEW')")
    @GetMapping
    @Operation(summary = "All rows in display order.")
    public ResponseEntity<SuccessResponse<List<MaterialClassResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Material classs retrieved successfully", materialClassService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; appended at the end of the list.")
    public ResponseEntity<SuccessResponse<MaterialClassResponse>> create(@Valid @RequestBody MaterialClassRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Material class created successfully", materialClassService.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; null fields are kept.")
    public ResponseEntity<SuccessResponse<MaterialClassResponse>> update(@PathVariable UUID id, @Valid @RequestBody MaterialClassRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Material class updated successfully", materialClassService.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its comments and attachments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        materialClassService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Material class deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<MaterialClassResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Material classs reordered successfully", materialClassService.reorder(request.getIds())));
    }
}
