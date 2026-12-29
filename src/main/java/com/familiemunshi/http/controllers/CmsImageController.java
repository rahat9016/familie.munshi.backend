package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.CmsImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "CMS images", description = "Picture upload for website content")
@RestController
@RequestMapping(API_BASE + CMS_IMAGES)
@RequiredArgsConstructor
public class CmsImageController {

    private final CmsImageService images;

    @PreAuthorize("@permissionAuthorizationService.hasAnyPermission(authentication, 'CMS_CREATE', 'CMS_UPDATE', 'CAREER_CREATE', 'CAREER_UPDATE')")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a JPG/PNG/WEBP picture; returns its key and URL.")
    public ResponseEntity<SuccessResponse<CmsImageService.Uploaded>> upload(@RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Image uploaded", images.upload(file)));
    }
}
