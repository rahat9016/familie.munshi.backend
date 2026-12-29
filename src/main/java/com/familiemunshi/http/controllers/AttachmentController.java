package com.familiemunshi.http.controllers;

import com.familiemunshi.common.utils.FileDownloads;
import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.requests.UpdateAttachmentRequest;
import com.familiemunshi.http.dtos.responses.AttachmentResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.jpa.daos.AttachmentDao;
import com.familiemunshi.service.AttachmentService;
import com.familiemunshi.service.PermissionAuthorizationService;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import com.familiemunshi.service.enums.PermissionCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.API_BASE;
import static com.familiemunshi.common.utils.Constants.ATTACHMENTS;

@Tag(name = "Attachments", description = "Files attached to any PLM row; permissions follow the owner")
@RestController
@RequestMapping(API_BASE + ATTACHMENTS + "/{ownerType}/{ownerId}")
@RequiredArgsConstructor
public class AttachmentController {

    private final AttachmentService attachmentService;
    private final PermissionAuthorizationService permissionAuthorizationService;

    @GetMapping
    @Operation(summary = "Attachments of one owner row, in display order.")
    public ResponseEntity<SuccessResponse<List<AttachmentResponse>>> list(
            Authentication authentication, @PathVariable String ownerType, @PathVariable UUID ownerId) {
        CellCommentOwnerType type = authorize(authentication, ownerType, false);
        return ResponseEntity.ok(SuccessResponse.of("Attachments retrieved successfully",
                attachmentService.list(type, ownerId).stream().map(AttachmentResponse::of).toList()));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload one file. revise=true: same file name becomes its next version.")
    public ResponseEntity<SuccessResponse<AttachmentResponse>> add(
            Authentication authentication, @PathVariable String ownerType, @PathVariable UUID ownerId,
            @RequestPart("file") MultipartFile file, @RequestParam(defaultValue = "false") boolean revise) {
        CellCommentOwnerType type = authorize(authentication, ownerType, true);
        AttachmentDao saved = attachmentService.add(type, ownerId, file, revise, actor(authentication));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.of("Attachment added successfully", AttachmentResponse.of(saved)));
    }

    @PutMapping(value = "/order", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save attachment order (every id once).")
    public ResponseEntity<SuccessResponse<List<AttachmentResponse>>> reorder(
            Authentication authentication, @PathVariable String ownerType, @PathVariable UUID ownerId,
            @Valid @RequestBody ReorderRequest request) {
        CellCommentOwnerType type = authorize(authentication, ownerType, true);
        return ResponseEntity.ok(SuccessResponse.of("Attachments reordered successfully",
                attachmentService.reorder(type, ownerId, request.getIds()).stream().map(AttachmentResponse::of).toList()));
    }

    @PatchMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Rename and/or describe an attachment.")
    public ResponseEntity<SuccessResponse<AttachmentResponse>> update(
            Authentication authentication, @PathVariable String ownerType, @PathVariable UUID ownerId,
            @PathVariable UUID id, @Valid @RequestBody UpdateAttachmentRequest request) {
        CellCommentOwnerType type = authorize(authentication, ownerType, true);
        return ResponseEntity.ok(SuccessResponse.of("Attachment updated successfully", AttachmentResponse.of(
                attachmentService.update(type, ownerId, id, request.getName(), request.getDescription()))));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an attachment and its file.")
    public ResponseEntity<SuccessResponse<Void>> delete(
            Authentication authentication, @PathVariable String ownerType, @PathVariable UUID ownerId,
            @PathVariable UUID id) {
        CellCommentOwnerType type = authorize(authentication, ownerType, true);
        attachmentService.delete(type, ownerId, id);
        return ResponseEntity.ok(SuccessResponse.of("Attachment deleted successfully", null));
    }

    @GetMapping("/{id}/content")
    @Operation(summary = "Stream the file body (download / in-page reader).")
    public ResponseEntity<InputStreamResource> content(
            Authentication authentication, @PathVariable String ownerType, @PathVariable UUID ownerId,
            @PathVariable UUID id) {
        CellCommentOwnerType type = authorize(authentication, ownerType, false);
        AttachmentDao dao = attachmentService.get(type, ownerId, id);
        return FileDownloads.attachment(dao.getFileName(), dao.getContentType(), dao.getSizeBytes(),
                attachmentService.open(dao));
    }

    private CellCommentOwnerType authorize(Authentication authentication, String ownerType, boolean write) {
        CellCommentOwnerType type = CellCommentOwnerType.from(ownerType);
        PermissionCode needed = write ? type.getUpdatePermission() : type.getViewPermission();
        if (!permissionAuthorizationService.hasPermission(authentication, needed.getCode())) {
            throw new AccessDeniedException("Missing permission " + needed.getCode());
        }
        return type;
    }

    private static UUID actor(Authentication authentication) {
        return UUID.fromString(authentication.getName());
    }
}
