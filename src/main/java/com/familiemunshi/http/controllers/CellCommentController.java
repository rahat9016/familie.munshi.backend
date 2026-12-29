package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.UpsertCellCommentRequest;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.CellCommentService;
import com.familiemunshi.service.PermissionAuthorizationService;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.API_BASE;
import static com.familiemunshi.common.utils.Constants.CELL_COMMENTS;

@Tag(name = "Cell Comments", description = "Comments on individual grid cells of any PLM grid")
@RestController
@RequestMapping(API_BASE + CELL_COMMENTS)
@RequiredArgsConstructor
public class CellCommentController {

    private final CellCommentService cellCommentService;
    private final PermissionAuthorizationService permissionAuthorizationService;

    @PutMapping(value = "/{ownerType}/{ownerId}/{columnKey}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create, replace or clear one cell comment. Needs the owner's UPDATE permission.", responses = {
            @ApiResponse(responseCode = "200", description = "Comment saved (data null when it was cleared)."),
            @ApiResponse(responseCode = "400", description = "Invalid owner type, key or color."),
            @ApiResponse(responseCode = "403", description = "Missing the owner's UPDATE permission."),
            @ApiResponse(responseCode = "404", description = "Owner row not found.")
    })
    public ResponseEntity<SuccessResponse<CellComment>> upsert(
            Authentication authentication,
            @PathVariable String ownerType,
            @PathVariable UUID ownerId,
            @PathVariable String columnKey,
            @RequestParam(required = false) String rowKey,
            @Valid @RequestBody UpsertCellCommentRequest request) {

        CellCommentOwnerType type = authorize(authentication, ownerType);
        CellComment saved = cellCommentService
                .upsert(type, ownerId, rowKey, columnKey, request.getHtml(), request.getColor())
                .orElse(null);
        return ResponseEntity.ok(SuccessResponse.of("Comment saved successfully", saved));
    }

    @DeleteMapping("/{ownerType}/{ownerId}/{columnKey}")
    @Operation(summary = "Delete one cell comment. Needs the owner's UPDATE permission.", responses = {
            @ApiResponse(responseCode = "200", description = "Comment deleted (or did not exist)."),
            @ApiResponse(responseCode = "403", description = "Missing the owner's UPDATE permission."),
            @ApiResponse(responseCode = "404", description = "Owner row not found.")
    })
    public ResponseEntity<SuccessResponse<Void>> delete(
            Authentication authentication,
            @PathVariable String ownerType,
            @PathVariable UUID ownerId,
            @PathVariable String columnKey,
            @RequestParam(required = false) String rowKey) {

        CellCommentOwnerType type = authorize(authentication, ownerType);
        cellCommentService.delete(type, ownerId, rowKey, columnKey);
        return ResponseEntity.ok(SuccessResponse.of("Comment deleted successfully", null));
    }

    private CellCommentOwnerType authorize(Authentication authentication, String ownerType) {
        CellCommentOwnerType type = CellCommentOwnerType.from(ownerType);
        if (!permissionAuthorizationService.hasPermission(authentication, type.getUpdatePermission().getCode())) {
            throw new AccessDeniedException("Missing permission " + type.getUpdatePermission().getCode());
        }
        return type;
    }
}
