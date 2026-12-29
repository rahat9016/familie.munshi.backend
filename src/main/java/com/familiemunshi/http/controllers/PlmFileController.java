package com.familiemunshi.http.controllers;

import com.familiemunshi.common.utils.FileDownloads;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.jpa.daos.PlmFileDao;
import com.familiemunshi.service.PlmFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "PLM files", description = "Bytes behind client ids kept in PLM JSON (full images, videos, PDFs, documents)")
@RestController
@RequestMapping(API_BASE + PLM_FILES)
@RequiredArgsConstructor
public class PlmFileController {

    private static final String VIEW = "@permissionAuthorizationService.hasAnyPermission(authentication, "
            + "'STYLE_VIEW', 'MATERIAL_VIEW', 'SIZE_CHART_VIEW', 'SUPPLIER_VIEW', 'CARE_LABEL_VIEW', 'PLAYBOOK_VIEW', "
            + "'DOCUMENT_VIEW', 'BOX_VIEW')";
    private static final String EDIT = "@permissionAuthorizationService.hasAnyPermission(authentication, "
            + "'STYLE_CREATE', 'STYLE_UPDATE', 'MATERIAL_UPDATE', 'SIZE_CHART_UPDATE', 'SUPPLIER_UPDATE', "
            + "'DOCUMENT_CREATE', 'DOCUMENT_UPDATE')";

    private final PlmFileService plmFileService;

    public record PlmFileResponse(String id, String contentType, long size, Instant updatedAt) {
        static PlmFileResponse of(PlmFileDao d) {
            return new PlmFileResponse(d.getId(), d.getContentType(), d.getSizeBytes(), d.getUpdatedAt());
        }
    }

    @PreAuthorize(EDIT)
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Store or replace the bytes of a file id.")
    public ResponseEntity<SuccessResponse<PlmFileResponse>> put(Authentication authentication, @PathVariable String id,
                                                                @RequestPart("file") MultipartFile file) {
        return ResponseEntity.ok(SuccessResponse.of("File saved successfully",
                PlmFileResponse.of(plmFileService.put(id, file, UUID.fromString(authentication.getName())))));
    }

    @PreAuthorize(VIEW)
    @GetMapping("/{id}/content")
    @Operation(summary = "The file's bytes, shown inline (scripts never run: sandbox CSP, inert types only).")
    public ResponseEntity<InputStreamResource> content(@PathVariable String id) {
        PlmFileDao dao = plmFileService.get(id);
        return FileDownloads.inline(dao.getContentType(), dao.getSizeBytes(), plmFileService.open(dao));
    }

    @PreAuthorize(EDIT)
    @DeleteMapping("/{id}")
    @Operation(summary = "Remove a file id (missing ids are ignored).")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable String id) {
        plmFileService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("File deleted successfully", null));
    }
}
