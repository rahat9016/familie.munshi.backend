package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.PlaybookOptionRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.PlaybookResponses.PlaybookOptionResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.PlaybookOptionService;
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

@Tag(name = "Playbook: Options", description = "Custom option lists used on styles, materials …")
@RestController
@RequestMapping(API_BASE + PLAYBOOK_OPTIONS)
@RequiredArgsConstructor
public class PlaybookOptionController {

    private final PlaybookOptionService playbookOptionService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'PLAYBOOK_VIEW')")
    @GetMapping
    @Operation(summary = "All rows in display order.")
    public ResponseEntity<SuccessResponse<List<PlaybookOptionResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Options retrieved successfully", playbookOptionService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'PLAYBOOK_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; appended at the end of the list.")
    public ResponseEntity<SuccessResponse<PlaybookOptionResponse>> create(@Valid @RequestBody PlaybookOptionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Option created successfully", playbookOptionService.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'PLAYBOOK_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; null fields are kept.")
    public ResponseEntity<SuccessResponse<PlaybookOptionResponse>> update(@PathVariable UUID id, @Valid @RequestBody PlaybookOptionRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Option updated successfully", playbookOptionService.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'PLAYBOOK_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its comments and attachments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        playbookOptionService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Option deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'PLAYBOOK_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<PlaybookOptionResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Options reordered successfully", playbookOptionService.reorder(request.getIds())));
    }
}
