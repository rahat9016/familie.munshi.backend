package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.http.dtos.responses.StyleResponses.StyleSectionResponse;
import com.familiemunshi.service.StyleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Style sections", description = "One workspace section across styles (size charts, POs, SKUs, ...)")
@RestController
@RequestMapping(API_BASE + STYLE_SECTIONS)
@RequiredArgsConstructor
public class StyleSectionController {

    private final StyleService styleService;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_VIEW')")
    @GetMapping("/{section}")
    @Operation(summary = "The section of the listed styles (`styles=a,b`), or of every style that has it.")
    public ResponseEntity<SuccessResponse<List<StyleSectionResponse>>> list(
            @PathVariable String section, @RequestParam(required = false) List<String> styles) {
        return ResponseEntity.ok(SuccessResponse.of("Sections retrieved successfully",
                styleService.sectionOf(section, styles)));
    }
}
