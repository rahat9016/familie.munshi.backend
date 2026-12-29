package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.BrowserDataBackupService;
import com.familiemunshi.service.BrowserDataBackupService.Backup;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Browser data backups", description = "Module data old app versions kept only in a browser")
@RestController
@RequestMapping(API_BASE + BROWSER_DATA_BACKUPS)
@RequiredArgsConstructor
@PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'DATA_BACKUP')")
public class BrowserDataBackupController {

    private final BrowserDataBackupService backups;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload one browser storage entry (field storageKey + file with its JSON text).")
    public ResponseEntity<SuccessResponse<Backup>> upload(Authentication auth, @RequestParam String storageKey,
                                                          @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Backup saved successfully",
                backups.upload(storageKey, file, UUID.fromString(auth.getName()))));
    }

    @GetMapping
    @Operation(summary = "Saved backups, newest first.")
    public ResponseEntity<SuccessResponse<List<Backup>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Backups retrieved successfully", backups.list()));
    }

    @GetMapping(ID + "/content")
    @Operation(summary = "Download a backup's JSON.")
    public ResponseEntity<InputStreamResource> content(@PathVariable UUID id) {
        BrowserDataBackupService.Content c = backups.content(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(c.filename(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new InputStreamResource(c.content()));
    }
}
