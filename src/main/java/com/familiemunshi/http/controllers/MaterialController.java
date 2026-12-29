package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.MaterialRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.MaterialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Materials", description = "Material library; documents via /attachments/MATERIAL/{id}")
@RestController
@RequestMapping(API_BASE + MATERIALS)
@RequiredArgsConstructor
public class MaterialController {

    private final MaterialService materialService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_VIEW')")
    @GetMapping
    @Operation(summary = "All materials in display order (flat IMaterial shape).")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Materials retrieved successfully", materialService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_VIEW')")
    @GetMapping(ID)
    @Operation(summary = "One material.")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(SuccessResponse.of("Material retrieved successfully", materialService.get(id)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; code = codePrefix + running number.")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> create(Authentication authentication,
                                                                       @Valid @RequestBody MaterialRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Material created successfully",
                materialService.create(request, UUID.fromString(authentication.getName()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; `details` merged key by key.")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> update(Authentication authentication, @PathVariable UUID id,
                                                                       @Valid @RequestBody MaterialRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Material updated successfully",
                materialService.update(id, request, UUID.fromString(authentication.getName()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with comments and documents.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        materialService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Material deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'MATERIAL_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Materials reordered successfully", materialService.reorder(request.getIds())));
    }
}
