package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.StyleColorwayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Style colorways", description = "Which library colorways a style uses")
@RestController
@RequestMapping(API_BASE)
@RequiredArgsConstructor
public class StyleColorwayController {

    public record ColorwayIdsRequest(@NotNull @Size(max = 500) List<@NotNull UUID> colorwayIds) {
    }

    private final StyleColorwayService service;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_VIEW')")
    @GetMapping(STYLES + "/{code}/colorways")
    @Operation(summary = "Colorway ids of a style, in its order.")
    public ResponseEntity<SuccessResponse<List<UUID>>> list(@PathVariable String code) {
        return ResponseEntity.ok(SuccessResponse.of("Style colorways", service.idsOf(code)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_UPDATE')")
    @PostMapping(STYLES + "/{code}/colorways")
    @Operation(summary = "Map colorways to the style (appended; already mapped ones are skipped).")
    public ResponseEntity<SuccessResponse<List<UUID>>> add(@PathVariable String code,
                                                           @Valid @RequestBody ColorwayIdsRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Colorways mapped", service.add(code, request.colorwayIds())));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_UPDATE')")
    @DeleteMapping(STYLES + "/{code}/colorways/{colorwayId}")
    @Operation(summary = "Unmap one colorway from the style.")
    public ResponseEntity<SuccessResponse<List<UUID>>> remove(@PathVariable String code, @PathVariable UUID colorwayId) {
        return ResponseEntity.ok(SuccessResponse.of("Colorway unmapped", service.remove(code, colorwayId)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_UPDATE')")
    @PutMapping(STYLES + "/{code}/colorways/order")
    @Operation(summary = "Reorder the style's colorways (every mapped id exactly once).")
    public ResponseEntity<SuccessResponse<List<UUID>>> reorder(@PathVariable String code,
                                                               @Valid @RequestBody ColorwayIdsRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Colorways reordered", service.reorder(code, request.colorwayIds())));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_VIEW')")
    @GetMapping(STYLE_COLORWAYS)
    @Operation(summary = "Every style's colorway ids: style number → ids.")
    public ResponseEntity<SuccessResponse<Map<String, List<UUID>>>> all() {
        return ResponseEntity.ok(SuccessResponse.of("Style colorways", service.all()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasAnyPermission(authentication, 'COLORWAY_VIEW', 'STYLE_VIEW')")
    @GetMapping(COLORWAYS + "/{id}/styles")
    @Operation(summary = "Style numbers that use a colorway.")
    public ResponseEntity<SuccessResponse<List<String>>> stylesOf(@PathVariable UUID id) {
        return ResponseEntity.ok(SuccessResponse.of("Styles of colorway", service.stylesOf(id)));
    }
}
