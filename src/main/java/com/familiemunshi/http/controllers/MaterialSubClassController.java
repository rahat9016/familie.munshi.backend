package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.MaterialSubClassRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.MaterialResponses.MaterialSubClassResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.MaterialSubClassService;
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

@Tag(name = "Materials: Sub Classes", description = "Sub classes of a material class")
@RestController
@RequestMapping(API_BASE + MATERIAL_SUB_CLASSES)
@RequiredArgsConstructor
public class MaterialSubClassController {

    private final MaterialSubClassService materialSubClassService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_VIEW')")
    @GetMapping
    @Operation(summary = "All rows in display order.")
    public ResponseEntity<SuccessResponse<List<MaterialSubClassResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Material sub classs retrieved successfully", materialSubClassService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; appended at the end of the list.")
    public ResponseEntity<SuccessResponse<MaterialSubClassResponse>> create(@Valid @RequestBody MaterialSubClassRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Material sub class created successfully", materialSubClassService.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; null fields are kept.")
    public ResponseEntity<SuccessResponse<MaterialSubClassResponse>> update(@PathVariable UUID id, @Valid @RequestBody MaterialSubClassRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Material sub class updated successfully", materialSubClassService.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its comments and attachments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        materialSubClassService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Material sub class deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<MaterialSubClassResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Material sub classs reordered successfully", materialSubClassService.reorder(request.getIds())));
    }
}
