package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.http.dtos.requests.StyleRequest;
import com.familiemunshi.http.dtos.requests.StyleSectionRequest;
import com.familiemunshi.http.dtos.responses.StyleResponses.*;
import com.familiemunshi.service.StyleService;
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
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Styles", description = "Styles (articles) by style number, their Properties and workspace sections; "
        + "documents via /attachments/STYLE/{id}")
@RestController
@RequestMapping(API_BASE + STYLES)
@RequiredArgsConstructor
public class StyleController {

    private final StyleService styleService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_VIEW')")
    @GetMapping
    @Operation(summary = "Every style, newest first.")
    public ResponseEntity<SuccessResponse<List<StyleResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Styles retrieved successfully", styleService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_VIEW')")
    @GetMapping("/workspaces")
    @Operation(summary = "Workspaces of several styles (`styles=a,b`, at most 200).")
    public ResponseEntity<SuccessResponse<List<WorkspaceResponse>>> workspaces(@RequestParam List<String> styles) {
        if (styles.size() > 200) styles = styles.subList(0, 200);
        return ResponseEntity.ok(SuccessResponse.of("Workspaces retrieved successfully", styleService.workspaces(styles)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_VIEW')")
    @GetMapping("/skus/lookup")
    @Operation(summary = "SKU by Variant # Production, Variant # Sample or Style SKU (null when none).")
    public ResponseEntity<SuccessResponse<SkuLookupResponse>> findSku(@RequestParam String code) {
        return ResponseEntity.ok(SuccessResponse.of("SKU lookup done", styleService.findSku(code).orElse(null)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_VIEW')")
    @GetMapping("/documents/{documentId}")
    @Operation(summary = "A style document by id, in any style (null when none).")
    public ResponseEntity<SuccessResponse<StyleDocumentResponse>> findDocument(@PathVariable String documentId) {
        return ResponseEntity.ok(SuccessResponse.of("Document lookup done", styleService.findDocument(documentId).orElse(null)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_VIEW')")
    @GetMapping("/{code}")
    @Operation(summary = "One style by style number.")
    public ResponseEntity<SuccessResponse<StyleResponse>> get(@PathVariable String code) {
        return ResponseEntity.ok(SuccessResponse.of("Style retrieved successfully", styleService.get(code)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; without `code` the next free 6-digit style number is assigned.")
    public ResponseEntity<SuccessResponse<StyleResponse>> create(Authentication authentication,
                                                                 @Valid @RequestBody StyleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Style created successfully",
                styleService.create(request, UUID.fromString(authentication.getName()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_UPDATE')")
    @PatchMapping(value = "/{code}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; `properties` merged key by key (null removes a key).")
    public ResponseEntity<SuccessResponse<StyleResponse>> update(@PathVariable String code,
                                                                 @Valid @RequestBody StyleRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Style updated successfully", styleService.update(code, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_DELETE')")
    @DeleteMapping("/{code}")
    @Operation(summary = "Delete with every section, comment and document.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable String code) {
        styleService.delete(code);
        return ResponseEntity.ok(SuccessResponse.of("Style deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_VIEW')")
    @GetMapping("/{code}/workspace")
    @Operation(summary = "Every saved workspace section of the style, with versions.")
    public ResponseEntity<SuccessResponse<WorkspaceResponse>> workspace(@PathVariable String code) {
        return ResponseEntity.ok(SuccessResponse.of("Workspace retrieved successfully", styleService.workspace(code)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_UPDATE')")
    @PutMapping(value = "/{code}/sections/{section}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Replace one section; 409 when `version` is not the saved one.")
    public ResponseEntity<SuccessResponse<SectionResponse>> saveSection(Authentication authentication,
                                                                       @PathVariable String code,
                                                                       @PathVariable String section,
                                                                       @Valid @RequestBody StyleSectionRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Section saved successfully",
                styleService.saveSection(code, section, request, UUID.fromString(authentication.getName()))));
    }
}
