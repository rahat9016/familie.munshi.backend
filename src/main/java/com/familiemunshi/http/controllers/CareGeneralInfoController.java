package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.CareGeneralInfoRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.CareLabelResponses.CareGeneralInfoResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.CareGeneralInfoService;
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

@Tag(name = "Care Labels: General Info", description = "General info rows of the care label catalog")
@RestController
@RequestMapping(API_BASE + CARE_GENERAL_INFOS)
@RequiredArgsConstructor
public class CareGeneralInfoController {

    private final CareGeneralInfoService careGeneralInfoService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_VIEW')")
    @GetMapping
    @Operation(summary = "All rows in display order.")
    public ResponseEntity<SuccessResponse<List<CareGeneralInfoResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("General infos retrieved successfully", careGeneralInfoService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; appended at the end of the list.")
    public ResponseEntity<SuccessResponse<CareGeneralInfoResponse>> create(@Valid @RequestBody CareGeneralInfoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("General info created successfully", careGeneralInfoService.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; null fields are kept.")
    public ResponseEntity<SuccessResponse<CareGeneralInfoResponse>> update(@PathVariable UUID id, @Valid @RequestBody CareGeneralInfoRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("General info updated successfully", careGeneralInfoService.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its comments and attachments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        careGeneralInfoService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("General info deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<CareGeneralInfoResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("General infos reordered successfully", careGeneralInfoService.reorder(request.getIds())));
    }
}
