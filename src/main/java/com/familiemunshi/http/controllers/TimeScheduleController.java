package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.TimeScheduleRequest;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.PlaybookResponses.TimeScheduleResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.TimeScheduleService;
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

@Tag(name = "Playbook: Time Schedules", description = "Milestone dates per collection drop")
@RestController
@RequestMapping(API_BASE + TIME_SCHEDULES)
@RequiredArgsConstructor
public class TimeScheduleController {

    private final TimeScheduleService timeScheduleService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'PLAYBOOK_VIEW')")
    @GetMapping
    @Operation(summary = "All rows in display order.")
    public ResponseEntity<SuccessResponse<List<TimeScheduleResponse>>> list() {
        return ResponseEntity.ok(SuccessResponse.of("Time schedules retrieved successfully", timeScheduleService.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'PLAYBOOK_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; appended at the end of the list.")
    public ResponseEntity<SuccessResponse<TimeScheduleResponse>> create(@Valid @RequestBody TimeScheduleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Time schedule created successfully", timeScheduleService.create(request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'PLAYBOOK_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; null fields are kept.")
    public ResponseEntity<SuccessResponse<TimeScheduleResponse>> update(@PathVariable UUID id, @Valid @RequestBody TimeScheduleRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Time schedule updated successfully", timeScheduleService.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'PLAYBOOK_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete with its comments and attachments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        timeScheduleService.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Time schedule deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'PLAYBOOK_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save row order (every id once).")
    public ResponseEntity<SuccessResponse<List<TimeScheduleResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Time schedules reordered successfully", timeScheduleService.reorder(request.getIds())));
    }
}
