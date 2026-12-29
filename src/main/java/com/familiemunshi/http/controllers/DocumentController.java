package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.DocumentRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.DocumentService;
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
import java.util.Map;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Documents", description = "Company and personnel documents; bytes via /plm-files/document-file:{id}")
@RestController
@RequestMapping(API_BASE + DOCUMENTS)
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService service;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'DOCUMENT_VIEW')")
    @GetMapping
    @Operation(summary = "Documents of one section (company | personnel) in display order.")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> list(@RequestParam String section) {
        return ResponseEntity.ok(SuccessResponse.of("Documents retrieved successfully", service.list(section)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'DOCUMENT_VIEW')")
    @GetMapping(ID)
    @Operation(summary = "One document.")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(SuccessResponse.of("Document retrieved successfully", service.get(id)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'DOCUMENT_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create with a client-made id.")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> create(@Valid @RequestBody DocumentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Document created successfully",
                service.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'DOCUMENT_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update.")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> update(@PathVariable UUID id,
                                                                       @Valid @RequestBody DocumentRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Document updated successfully", service.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'DOCUMENT_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its file, picture and comments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Document deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'DOCUMENT_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save the order of one section (every id once).")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> reorder(@RequestParam String section,
                                                                              @Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Documents reordered successfully",
                service.reorder(section, request.getIds())));
    }
}
