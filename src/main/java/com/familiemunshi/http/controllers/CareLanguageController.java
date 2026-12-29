package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.CareLanguageRequest;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.CareLanguageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.familiemunshi.common.utils.Constants.API_BASE;
import static com.familiemunshi.common.utils.Constants.CARE_LANGUAGES;

@Tag(name = "Care Labels: Languages", description = "Languages added with + beyond the built-in chips")
@RestController
@RequestMapping(API_BASE + CARE_LANGUAGES)
@RequiredArgsConstructor
public class CareLanguageController {

    private final CareLanguageService careLanguageService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CARE_LABEL_VIEW')")
    @GetMapping
    @Operation(summary = "Custom languages, oldest first.")
    public ResponseEntity<SuccessResponse<List<String>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Languages retrieved successfully", careLanguageService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasAnyPermission(authentication, 'CARE_LABEL_CREATE', 'CARE_LABEL_UPDATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Add a language (idempotent); returns the full custom list.")
    public ResponseEntity<SuccessResponse<List<String>>> add(@Valid @RequestBody CareLanguageRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Language saved successfully", careLanguageService.add(request.name())));
    }
}
