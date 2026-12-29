package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.PaginatedResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.AuditLogService;
import com.familiemunshi.service.AuditLogService.Entry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Audit log", description = "Who changed what in the admin")
@Validated
@RestController
@RequestMapping(API_BASE + AUDIT_LOG)
@RequiredArgsConstructor
@PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'AUDIT_VIEW')")
public class AuditLogController {

    private final AuditLogService audit;

    @GetMapping
    @Operation(summary = "Admin write requests, newest first; filter by text, resource, user and day range. "
            + "For deep paging pass before=<id of the last row seen> (keyset, ignores page).")
    public ResponseEntity<PaginatedResponse<Entry>> list(@RequestParam(defaultValue = "1") @Min(1) int page,
                                                         @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit,
                                                         @RequestParam(required = false) String search,
                                                         @RequestParam(required = false) String resource,
                                                         @RequestParam(required = false) UUID actorId,
                                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                         @RequestParam(required = false) @Min(1) Long before) {
        Page<Entry> result = audit.page(page, limit, search, resource, actorId, from, to, before);
        return ResponseEntity.ok(PaginatedResponse.of("Audit log retrieved successfully", result, result.getContent()));
    }

    @GetMapping("/resources")
    @Operation(summary = "Resources that appear in the log (filter options).")
    public ResponseEntity<SuccessResponse<List<String>>> resources() {
        return ResponseEntity.ok(SuccessResponse.of("Resources retrieved successfully", audit.resources()));
    }
}
