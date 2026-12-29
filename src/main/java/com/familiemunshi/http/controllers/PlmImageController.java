package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.PlmImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import static com.familiemunshi.common.utils.Constants.API_BASE;
import static com.familiemunshi.common.utils.Constants.PLM_IMAGES;

@Tag(name = "PLM Images", description = "Image upload for PLM grids; store the returned URL (or key) on the entity")
@RestController
@RequestMapping(API_BASE + PLM_IMAGES)
@RequiredArgsConstructor
public class PlmImageController {

    private final PlmImageService plmImageService;

    @PreAuthorize("@permissionAuthorizationService.hasAnyPermission(authentication, "
            + "'SUPPLIER_UPDATE', 'SIZE_CHART_UPDATE', 'SIZE_CHART_CREATE', 'CARE_LABEL_CREATE', 'CARE_LABEL_UPDATE', 'PLAYBOOK_CREATE', 'PLAYBOOK_UPDATE', 'MATERIAL_CREATE', 'MATERIAL_UPDATE', 'STYLE_CREATE', 'STYLE_UPDATE')")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload one image (jpg, png, webp). Returns { key, url }.")
    public ResponseEntity<SuccessResponse<PlmImageService.Uploaded>> upload(@RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.of("Image uploaded successfully", plmImageService.upload(file)));
    }
}
